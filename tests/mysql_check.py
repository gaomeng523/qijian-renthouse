"""Standalone integration check. Only starts a disposable MySQL on a random loopback port."""
from pathlib import Path
from tempfile import TemporaryDirectory
import os
import re
import socket
import subprocess
import time
import pymysql

here = Path(__file__).resolve().parent
mysql = Path(os.environ.get("MYSQL_TEST_HOME", "C:/Program Files/MySQL/MySQL Server 8.0"))
schema = here.parent / "backend/deploy/local/sql"


def run(java, cp, tmp):
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    with TemporaryDirectory() as work:
        data = Path(work) / "data"
        opts = [mysql / "bin/mysqld.exe", "--no-defaults", "--basedir=" + str(mysql),
                "--datadir=" + str(data), "--skip-log-bin", "--innodb-buffer-pool-size=32M",
                "--secure-file-priv=NULL", "--console"]
        subprocess.run([*opts, "--initialize-insecure"], check=True, cwd=work, timeout=90)
        db = subprocess.Popen([*opts, "--bind-address=127.0.0.1", "--mysqlx=OFF",
                               "--port=" + str(port)], cwd=work)
        conn = None
        try:
            for attempt in range(80):
                if db.poll() is not None:
                    raise RuntimeError("Temporary server failed to start")
                try:
                    conn = pymysql.connect(host="127.0.0.1", port=port, user="root",
                                           connect_timeout=2, autocommit=True)
                    break
                except pymysql.err.OperationalError:
                    time.sleep(0.25)
            if not conn:
                raise RuntimeError("Timeout waiting for temporary database")
            with conn.cursor() as c:
                c.execute("SELECT @@datadir")
                if Path(c.fetchone()[0]).resolve() != data.resolve():
                    raise RuntimeError("Unexpected data directory")
                c.execute("CREATE DATABASE rental_checks CHARACTER SET utf8mb4")
                c.execute("USE rental_checks")
                for script in sorted(schema.glob("0[567]-*.sql")):
                    for ddl in re.findall(r"CREATE TABLE IF NOT EXISTS .*?ENGINE=InnoDB.*?;", script.read_text(encoding="utf8"), re.S):
                        c.execute(ddl)
            return subprocess.run([java, "-Dfile.encoding=UTF-8", "-cp", cp,
                                   here / "ConcurrentCheck.java", str(port)], cwd=tmp, timeout=90)
        finally:
            if conn:
                try:
                    with conn.cursor() as c:
                        c.execute("SELECT @@datadir")
                        if Path(c.fetchone()[0]).resolve() == data.resolve():
                            c.execute("SHUTDOWN")
                finally:
                    conn.close()
            try:
                db.wait(timeout=12)
            except subprocess.TimeoutExpired:
                db.terminate()
                db.wait(timeout=10)

