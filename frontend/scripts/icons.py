import subprocess,json,os
from pathlib import Path
from playwright.sync_api import sync_playwright
os.chdir(Path(__file__).resolve().parents[1])
icons=json.loads(subprocess.check_output(['node','-e',"""const l=require('lucide-vue-next'),{h}=require('vue'),{renderToString}=require('vue/server-renderer');Promise.all(['House','Heart','CalendarDays','MessageCircle','UserRound'].map(k=>renderToString(h(l[k],{size:64})))).then(x=>console.log(JSON.stringify(x)))"""]))
Path('src/static').mkdir(exist_ok=True)
with sync_playwright() as p:
 b=p.chromium.launch(channel='chrome')
 t=b.new_page(viewport={'width':72,'height':72})
 for i,svg in enumerate(icons):
  for suffix,color in [('','#71827e'),('s','#008572')]:
   t.set_content('<body style="margin:4px;color:'+color+'">'+svg+'</body>')
   t.screenshot(path='src/static/'+str(i)+suffix+'.png',omit_background=True)
 b.close()

