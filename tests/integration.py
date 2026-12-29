"""Run the compiled local services with isolated databases and real gateway routes."""
from pathlib import Path
from tempfile import TemporaryDirectory
import contextlib
import json
import os
import re
import secrets
import shutil
import socket
import subprocess
import sys
import time
import urllib.request
import pymysql
from toolchain import executable, mysql_home

here = Path(__file__).resolve().parent
repo = here.parent / 'backend'
ui = here.parent / 'frontend'
local = repo / 'deploy/local'
sys.path.insert(0, str(local))
from bootstrap import credentials, seed
if not os.getenv('MIDDLEWARE_HOME'):
    raise SystemExit('Set MIDDLEWARE_HOME to the directory containing nacos, erlang and rabbitmq_server-3.13.7')
middleware = Path(os.environ['MIDDLEWARE_HOME']).resolve()
mysql, mysqld = mysql_home()
client = executable('mysql', home='MYSQL_TEST_HOME')
java = executable('java', home='JAVA_HOME')
redis = executable('redis-server', override='REDIS_TEST_EXE')
erlang = Path(os.getenv('ERLANG_HOME', middleware / 'erlang'))
rabbit = Path(os.getenv('RABBITMQ_HOME', middleware / 'rabbitmq_server-3.13.7')) / 'sbin'


def broker_command(name):
    if os.name == 'nt':
        return ['cmd.exe', '/c', str(rabbit / (name + '.bat'))]
    return [str(rabbit / name)]


host = '127.0.0.1'
ports = {'mysql':13327, 'redis':16387, 'nacos':18848, 'rabbit':15677, 'ui':15189,
         'gateway':28080,'admin':28081,'portal':28083,'house':28084,'chat':28086,'order':28087}
base = f"http://{host}:{ports['ui']}"
names = ['gateway','admin','portal','house','chat','order']
proc = {}
password = secrets.token_hex(16)


def running(port):
    with socket.socket() as s:
        s.settimeout(.35)
        return s.connect_ex((host,port))==0


def require(check, title, timeout=90):
    until = time.monotonic()+timeout
    while time.monotonic()<until:
        for name,p in proc.items():
            if p.poll() is not None:
                raise RuntimeError(name+' stopped')
        try:
            if check():
                print('READY',title,flush=True)
                return
        except (OSError, ValueError):
            pass
        time.sleep(1)
    raise TimeoutError(title)


def start(name,args,**env):
    with (work/(name+'.log')).open('wb') as log:
        proc[name] = subprocess.Popen(args, cwd=work, stdout=log, stderr=subprocess.STDOUT,
                env=dict(os.environ,**env), creationflags=subprocess.CREATE_NO_WINDOW)


def init_database():
    opts=[mysqld,'--no-defaults','--basedir='+str(mysql),
          '--datadir='+str(work/'data'),'--skip-log-bin','--innodb-buffer-pool-size=64M',
          '--secure-file-priv=NULL','--console']
    with (work/'init.log').open('wb') as log:
        subprocess.run(opts+['--initialize-insecure'],cwd=work,check=True,stdout=log,stderr=subprocess.STDOUT)
    init=work/'init.sql'
    init.write_text("ALTER USER 'root'@'localhost' IDENTIFIED BY '"+password+"';\n")
    start('mysql',opts+['--init-file='+str(init),'--bind-address='+host,'--mysqlx=OFF','--port='+str(ports['mysql'])])
    require(lambda:running(ports['mysql']),'MySQL')
    with pymysql.connect(host=host,port=ports['mysql'],user='root',password=password) as db:
        with db.cursor() as c:
            c.execute('SELECT @@datadir')
            if Path(c.fetchone()[0]).resolve()!=(work/'data').resolve():
                raise RuntimeError('Wrong data directory')
    scripts=sorted((local/'sql').glob('0[1-8]-*.sql'))
    if [f.name[:2] for f in scripts]!=[f'0{i}' for i in range(1,9)]:
        raise RuntimeError('Expected local SQL scripts 01 through 08')
    for f in scripts:
        sql=f.read_text(encoding='utf-8-sig')
        if f.name.startswith('03'):
            sql=seed(sql,os.environ['ADMIN_AES_KEY'],os.environ['QIJIAN_ADMIN_PASSWORD'])
        if f.name.startswith('06'):
            old='\n'.join(line for line in sql.splitlines() if 'sender_from' not in line)
        if f.name.startswith('08'):
            # Exercise an upgrade twice on a copy of the old schema, separate from UI fixtures.
            legacy=old.replace('renthousejava_dev','qijian_legacy')
            upgrade=sql.replace('renthousejava_dev','qijian_legacy')
            sql+='\nCREATE DATABASE qijian_legacy;\n'+legacy+"""
INSERT INTO chat_session (id,user_id,target_id) VALUES (1,11,22);
INSERT INTO chat_message (session_id,sender_id,receiver_id,content)
VALUES (1,11,22,'hello'),(1,22,11,'reply');
"""+upgrade+'\n'+upgrade
        if f.name.startswith('04'):
            sql=sql.replace('127.0.0.1:3307/',host+':'+str(ports['mysql'])+'/')
            sql=re.sub(r'(?m)^    password: .+$','    password: '+password,sql,count=1)
            sql=sql.replace('port: 6379','port: '+str(ports['redis'])).replace('port: 5672','port: '+str(ports['rabbit']))
            if 'send-message: false' not in sql:
                raise RuntimeError('Requires local SMS mode')
        with (work/'seed.log').open('ab') as log:
            result=subprocess.run([client,'--no-defaults','--host='+host,'--port='+str(ports['mysql']),
                '--user=root','--default-character-set=utf8mb4'],cwd=work,env=dict(os.environ,MYSQL_PWD=password),
                input=sql.encode(),stdout=log,stderr=subprocess.STDOUT)
            if result.returncode: raise RuntimeError('Failed seeding '+f.name)
    with pymysql.connect(host=host,port=ports['mysql'],user='root',password=password) as db:
        with db.cursor() as c:
            c.execute('SELECT sender_from FROM qijian_legacy.chat_message ORDER BY id')
            assert c.fetchall()==(('app',),('sys',))
    print('READY 8 SQL scripts, legacy migration and repeat migration',flush=True)


def start_app(name):
    module='meng-'+name
    jar=repo/module/'target'/(module+'.jar') if name=='gateway' else repo/module/(module+'-service')/'target'/(module+'-service.jar')
    start(name,[java,*jvm,'-jar',jar,'--server.address='+host,'--server.port='+str(ports[name]),
          '--spring.cloud.nacos.discovery.ip='+host,'--sms.send-message=false'],
          RUN_ENV='dev',NACOS_ADDR=host+':'+str(ports['nacos']))


def start_stack():
    init_database()
    start('redis',[redis,'--port',str(ports['redis']),'--bind',host,'--save','','--appendonly','no'])
    os.environ['ERL_EPMD_PORT']='14369'
    pattern = 'erts-*/bin/epmd.exe' if os.name == 'nt' else 'erts-*/bin/epmd'
    epmd = next(erlang.glob(pattern), None) or executable('epmd', home='ERLANG_HOME')
    start('epmd',[epmd,'-address',host,'-port','14369'])
    require(lambda:running(14369),'Erlang')
    start('rabbit',broker_command('rabbitmq-server'),
          ERLANG_HOME=str(erlang),RABBITMQ_BASE=str(work/'broker'),RABBITMQ_NODENAME='qijiantest@localhost',
          RABBITMQ_NODE_PORT=str(ports['rabbit']),RABBITMQ_NODE_IP_ADDRESS=host,RABBITMQ_DIST_PORT='35677')
    home=work/'nacos'
    shutil.copytree(middleware/'nacos/conf',home/'conf')
    conf=(local/'nacos/application.properties').read_text(encoding='utf8')
    conf=conf.replace('127.0.0.1:3307/',host+':'+str(ports['mysql'])+'/')
    conf=conf.replace('server.port=8848','server.address='+host+'\nserver.port='+str(ports['nacos']))
    conf=re.sub(r'(?m)^db.password.0=.*$','db.password.0='+password,conf)
    (home/'conf/application.properties').write_text(conf,encoding='utf8')
    start('nacos',[java,*jvm,'-Dnacos.standalone=true','-Dnacos.home='+str(home),'-Dserver.port=18848','-Dserver.address=127.0.0.1','-jar',
          middleware/'nacos/target/nacos-server.jar','--spring.config.additional-location=file:'+str(home)+'/conf/','--server.port=18848',
          '--logging.config='+(home/'conf/nacos-logback.xml').as_uri()])
    require(lambda:running(ports['redis']),'Redis')
    require(lambda:running(ports['rabbit']),'RabbitMQ')
    require(lambda:running(ports['nacos']+1000) and running(ports['nacos']),'Nacos')
    for name in names:
        start_app(name)
    key=os.environ['ADMIN_AES_KEY']
    start('ui',['node',ui/'demo/server.mjs'], ADMIN_AES_KEY=key, PORT=str(ports['ui']), GATEWAY=f"http://{host}:{ports['gateway']}")
    require(lambda:all(running(ports[n]) for n in names+['ui']),'6 Java services + frontend')
    def check_gateway():
        with urllib.request.urlopen(urllib.request.Request(base+'/api/portal/home/nologin/houses',data=b'{}',headers={'Content-Type':'application/json'}),timeout=4) as r:
            obj=json.load(r)
            return obj.get('code')==200000 and obj['data']['totals']>=3
    require(check_gateway,'house search via frontend proxy and gateway',60)


def verify_stack(folder):
    # Check the actual Nacos client snapshots before exercising any write operation.
    required={'mysql':f"jdbc:mysql://{host}:{ports['mysql']}/renthousejava_dev",
              'redis':f"port: {ports['redis']}", 'rabbitmq':f"port: {ports['rabbit']}",
              'sms':'send-message: false'}
    for key,expected in required.items():
        files=[p for p in (folder/'nacos/config').rglob('share-'+key+'-dev.yaml') if p.stat().st_size]
        if len(files)!=1 or expected not in files[0].read_text(encoding='utf8'):
            raise RuntimeError('Test configuration mismatch: '+key)
    pw=re.search("IDENTIFIED BY '([^']+)'",(folder/'init.sql').read_text())[1]
    with pymysql.connect(host=host,port=ports['mysql'],user='root',password=pw,connect_timeout=4) as db:
        with db.cursor() as c:
            c.execute("SELECT @@datadir, COUNT(*) FROM information_schema.processlist WHERE db='renthousejava_dev'")
            path,connections=c.fetchone()
            if Path(path).resolve()!=(folder/'data').resolve() or not connections:
                raise RuntimeError('Isolated business database is not in use')
    print('READY isolated DB, Redis, RabbitMQ and local SMS',flush=True)


def cleanup():
    for name in reversed(list(proc)):
        p=proc[name]
        if p.poll() is not None: continue
        if name=='rabbit':
            with contextlib.suppress(Exception):
                subprocess.run([*broker_command('rabbitmqctl'),'shutdown'],
                    cwd=work,env=dict(os.environ,ERLANG_HOME=str(erlang),RABBITMQ_BASE=str(work/'broker'),
                    RABBITMQ_NODENAME='qijiantest@localhost'),stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL,timeout=20)
        if name=='mysql':
            with contextlib.suppress(Exception):
                with pymysql.connect(host=host,port=ports[name],user='root',password=password) as conn:
                    with conn.cursor() as c:
                        c.execute('SELECT @@datadir')
                        if Path(c.fetchone()[0]).resolve()==(work/'data').resolve():
                            c.execute('SHUTDOWN')
                p.wait(timeout=12)
        if p.poll() is None: p.terminate()
        p.wait(timeout=10)


if __name__=='__main__':
    os.environ['ADMIN_AES_KEY'],os.environ['QIJIAN_JWT_SECRET']=credentials()
    os.environ['QIJIAN_ADMIN_PASSWORD']=secrets.token_hex(10)
    for port in [*ports.values(),19848,19849,35677,14369]:
        if running(port): raise RuntimeError('Port already in use '+str(port))
    with TemporaryDirectory(prefix='qijian_it_') as tmp:
        work=Path(tmp)
        print('WORK',work,flush=True)
        jvm=['-Xms64m','-Xmx384m','-XX:ActiveProcessorCount=2','-Dfile.encoding=UTF-8','-Duser.home='+tmp]
        try:
            start_stack()
            subprocess.run([sys.executable,'-B','-X','utf8',here/'live_browser.py',work],check=True)
        except Exception:
            for name,p in proc.items():
                if p.poll() is not None or name in ('rabbit','nacos'):
                    log=(work/(name+'.log')).read_text(encoding='utf8',errors='replace')
                    for line in [s for s in log.splitlines() if 'Caused by:' in s or 'ERROR' in s or '[error]' in s or 'started on port' in s][:5]:
                        print(name,line[:160].replace(password,'***'))
            raise
        finally:
            cleanup()

