const $=s=>document.querySelector(s), paths={
home:'M3 10L12 3L21 10V21H15V14H9V21H3Z',
heart:'M12 21L3 12C-2 5 7 0 12 7C17 0 26 5 21 12Z',
cal:'M3 5H21V21H3ZM7 3V7M17 3V7M3 10H21M9 15L11 17L15 13',
chat:'M21 11A9 8.5 0 0 1 8 19L3 21L4 16A9 8.5 0 1 1 21 11ZM8 11H8.1M12 11H12.1M16 11H16.1',
search:'M18 10A7.5 7.5 0 1 1 3 10A7.5 7.5 0 1 1 18 10M16 16L21 21',
back:'M15 5L8 12L15 19',pin:'M12 22Q-3 6 12 2Q27 6 12 22ZM15 10A3 3 0 1 1 9 10A3 3 0 1 1 15 10',
time:'M22 12A10 10 0 1 1 2 12A10 10 0 1 1 22 12M12 6V12L16 14',
check:'M4 12L10 18L21 6',building:'M3 21H21M5 21V3H16V21M16 10H20V21M9 8H12M9 12H12M9 16H12',
filter:'M3 7H9M13 7H21M3 17H14M18 17H21M9 4V10H13V4ZM14 14V20H18V14Z',close:'M5 5L19 19M5 19L19 5'}
const I=k=>`<svg viewBox="0 0 24 24"><path d="${paths[k]}"/></svg>`,B=(t,a,c='')=>`<button class="${c}" onclick="${a}">${t}</button>`,pic=i=>`<img src="assets/${i}.jpg" alt="房源室内样图">`,esc=s=>s.replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;')
let houses=[['春江花月','上城','南向阳光两居',4200,76,'2室1厅','整租','近地铁'],['绿城桂花园','西湖','落地窗一居',3200,48,'1室1厅','整租','独立阳台'],['滨江金色海岸','滨江','朝南主卧',1850,24,'3室1厅','合租','独卫'],['万科西庐','西湖','明亮大两居',3950,82,'2室1厅','整租','可养宠物'],['钱塘春晓','滨江','江景一居',2800,42,'1室1厅','整租','近地铁'],['采荷新村','上城','舒适次卧',1600,18,'2室1厅','合租','近地铁'],['紫金庭园','西湖','精装三居',5200,112,'3室2厅','整租','可养宠物'],['东方郡','滨江','精致一居',3050,46,'1室1厅','整租','独立阳台']]
let status=['待确认','已确认','已完成','已取消'], orders=['林晓雨','沈一航','陈嘉宁','陆瑶','周宇','王佳','叶青','杜远'].map((name,i)=>({name,h:i,phone:'1380000020'+i,date:['12月18日 09:00','12月18日 14:00','12月18日 16:00','12月19日 10:00','12月19日 15:00','12月17日 09:00','12月16日 14:00','12月16日 10:00'][i],s:[0,0,1,0,1,2,2,3][i],note:i?'请提前电话联系':'希望看一下小区的停车位。',mine:i===1,id:1088-i}))
let admin=false,page='home',section=0,h=0,day=0,slot=1,filter='',q='',sort=false,fav=new Set([4]),down=new Set(),drawer=null,tab=-1,query='',messages={},timer,news=false,photo=0
function toast(t){$('#toast').textContent=t;clearTimeout(timer);timer=setTimeout(()=>$('#toast').textContent='',2100)}
function go(p,i=h){page=p;h=i;photo=i;render()}
const brand=`<b class="brand"><i>${I('home')}</i>栖间</b>`,tags=a=>`<small>${a[1]}区　·　${a[5]}　·　${a[4]}㎡</small><div class="tags"><span>${a[6]}</span><span>${a[7]}</span></div>`,price=a=>`<strong class="price">¥${a[3]}<em> /月</em></strong>`,badge=s=>`<span class="badge s${s}">${status[s]}</span>`
function heart(i){return B(I('heart'),`event.stopPropagation();fav.has(${i})?fav.delete(${i}):fav.add(${i});render(true)`,'heart '+(fav.has(i)?'liked':''))}
function list(){
 let ids=houses.map((a,i)=>i).filter(i=>!down.has(i)&& (page==='fav'?fav.has(i):houses[i].join('').includes(q)&&(!filter||houses[i].includes(filter)||(filter==='3000元内'&&houses[i][3]<=3000))))
 if(page==="home"&&!q&&!filter&&!sort)ids.shift();if(sort)ids.sort((i,j)=>houses[i][3]-houses[j][3])
 return ids.map(i=>{let a=houses[i];return `<article onclick="go('detail',${i})">${pic(i)}<div><b>${a[0]}</b>${tags(a)}${price(a)}</div>${heart(i)}</article>`}).join('')||'<center>暂无符合条件的房源</center>'
}
function home(){
 let i=houses.findIndex((a,j)=>!down.has(j)),a=houses[i]
 return `<div class="loc">${I('pin')} 杭州</div><div class="pad"><form class="search" onsubmit="event.preventDefault();q=this.kw.value.trim();render() ">${I('search')}<input name="kw" value="${esc(q)}" placeholder="搜索小区、区域或房源特色"><button>搜索</button></form>
 ${!q&&!filter&&a?`<div class="hero" onclick="go('detail',${i})">${pic(i)}<div><label>本周精选</label><h2>${a[0]} · ${a[2]}</h2>${a[1]}区　/　${a[4]}㎡　/　¥${a[3]} 每月</div></div>`:''}
 <div class="row"><h3>${q?'搜索结果':'为你推荐'}</h3>${B(sort?'租金从低到高 ↑':'综合排序 ↓','sort=!sort;render()')}</div>
 <div class="chips">${['','整租','合租','近地铁','3000元内'].map(v=>B(v||'全部',`filter='${v}';render()`,filter===v?'active':'')).join('')}</div>${list()}</div>`
}
const times=['09:00','10:00','11:00','14:00','15:00','16:00'], days=['周五','周六','周日','周一','周二']
function mini(i){return `<div class="mini">${pic(i)}<div><b>${houses[i][0]} · ${houses[i][6]}</b><small>${houses[i][5]}　${houses[i][4]}㎡　¥${houses[i][3]}/月</small></div></div>`}
function mobile(){
 let a=houses[h],body='',foot='',title={detail:'房源详情',book:'预约看房',fav:'我的收藏',orders:'看房预约',chat:'消息',dialog:'顾问小林'}[page]
 if(page==='home')body=home()
 if(page==='fav')body=`<div class="pad">${list()}</div>`
 if(page==='detail'){
 body=`<div class="cover">${pic(photo)}${heart(h)}</div><div class="pad"><h2>${a[0]} · ${a[2]}</h2>${price(a)}${tags(a)}
 <div class="stats">${[a[5],a[4]+'㎡','南','6/12层'].map((v,i)=>`<b>${v}<small>${['户型','面积','朝向','楼层'][i]}</small></b>`).join('')}</div>
 <h3>位置</h3>${I('pin')} 杭州市 · ${a[1]}区 · ${a[0]}<h3>房源介绍</h3><p>采光充足，配有床、衣柜、空调和洗衣机。小区周边有生鲜超市，支持提前预约实地看房。</p></div>`
 foot=B(I('chat')+' 在线咨询',"go('dialog')",'soft')+(down.has(h)?'已下架':B('预约看房',"go('book')",'primary'))
 }
 if(page==='book'){
 body=`<div class="pad">${mini(h)}<h3>看房日期</h3><div class="grid days">${days.map((v,i)=>B(v+'<br>12/'+(18+i),`day=${i};render(true)`,day===i?'active':'')).join('')}</div><h3>到访时间</h3><div class="grid">${times.map((v,i)=>B(v,`slot=${i};render(true)`,slot===i?'active':'')).join('')}</div>
 <h3>联系信息</h3><form id="booking" onsubmit="event.preventDefault();submitOrder(this)"><label>姓名<input name="person" required maxlength="15" value="沈一航"></label><label>手机号<input name="tel" required pattern="1[0-9]{10}" value="13800000201"></label><label>备注<input name="note" maxlength="80" placeholder="选填，如希望了解车位情况"></label></form></div>`
 foot='<button class="primary" form="booking">提交预约</button>'
 }
 if(page==='orders')body=orders.map((o,i)=>o.mine?`<section><div class="row"><b>${I('cal')} ${o.date}</b>${badge(o.s)}</div>${mini(o.h)}<p>${['已提交，等待管家确认时间。','时间已确认，请在小区正门与管家会合。','看房已完成，欢迎继续咨询。','预约已取消，可重新选择时间。'][o.s]}</p><div class="end">${o.s<2?B('取消预约',`change(${i},3)`):''}${B('联系管家',`go('dialog',${o.h})`,'soft')}</div></section>`:'').join('')
 if(page==='chat')body=`<div class="pad">${B(I('cal')+'　预约通知　'+(news?'有新进展':'查看预约记录'),"news=false;go('orders')",'notice')}${[...new Set([...Object.keys(messages).map(Number),1])].map(i=>`<article onclick="go('dialog',${i})">${pic(i)}<div><b>顾问小林 · ${houses[i][0]}</b><small>${messages[i]?.at(-1)||'您好，想了解这套房子吗？'}</small></div></article>`).join('')}</div>`
 if(page==='dialog'){
 body=`<section>${mini(h)}${down.has(h)?'已下架':B('预约看房',"go('book')",'soft')}</section><div class="bubble">您好，想了解这套房子吗？</div>${(messages[h]||[]).map(m=>`<div class="bubble mine">${m}</div>`).join('')}`
 foot=`<form class="row" onsubmit="event.preventDefault();if(this.msg.value.trim()){(messages[h]??=[]).push(esc(this.msg.value));render()}"><input name="msg" placeholder="输入消息…" maxlength="200"><button class="primary">发送</button></form>`
 }
 const back=page==='book'?'detail':page==='dialog'?'chat':'home'
 return `<main class="phone"><div class="system">9:41 <span>▮▮▮　5G　▰</span></div><div class="nav">${!foot?'':B(I('back'),`go('${back}')`)}${title||brand}<span class="capsule">••• │ ◉</span></div><div class="scroll ${['orders','dialog'].includes(page)?'tint':''}">${body}</div><footer class="${foot?'actions':''}">${foot||['home','fav','orders','chat'].map((p,i)=>B(I(['home','heart','cal','chat'][i])+['找房','收藏','预约','消息'][i]+(news&&i===3?' •':''),`go('${p}')`,page===p?'on':'')).join('')}</footer></main>`
}
function submitOrder(f){
 if(!f.person.value.trim()||down.has(h))return toast('请检查姓名和房源状态')
 let date='12月'+(18+day)+'日 '+times[slot]
 if(orders.some(o=>o.mine&&o.s<2&&o.date===date&&o.h===h))return toast('已有相同时段的预约')
 orders.unshift({mine:true,name:esc(f.person.value.trim()),phone:f.tel.value,date,h,note:esc(f.note.value),s:0,id:orders[0].id+1});query='';tab=-1;section=0;go('orders');toast('预约已提交')
}
function change(i,s){if(s===3&&!confirm('确定取消这次看房预约？'))return;orders[i].s=s;if(admin&&orders[i].mine)news=true;drawer=null;render();toast('预约'+status[s])}
function desktop(){
let titles=['看房预约','房源管理'],o=orders[drawer]
let rows=section?houses.map((a,i)=>a.join('').includes(query)?`<tr><td>${mini(i)}</td><td>杭州 · ${a[1]}</td><td>${a[6]}</td><td>¥${a[3]}/月</td><td>${down.has(i)?'已下架':'已上架'}</td><td>${B(down.has(i)?'上架':'下架',`down.has(${i})?down.delete(${i}):down.add(${i});render()`,'link')}</td></tr>`:'').join(''):orders.map((r,i)=>(tab===-1||tab===r.s)&&[r.name,r.phone,houses[r.h][0],r.id].join('').includes(query)?`<tr><td>${mini(r.h)}</td><td><b>${r.name}</b><small>${r.phone.slice(0,3)}****${r.phone.slice(-4)}</small></td><td>${r.date}</td><td>${badge(r.s)}</td><td>${B('详情',`drawer=${i};render()`,'link')}${r.s<2?B(r.s?'完成看房':'确认预约',`change(${i},${r.s+1})`,'outline'):''}</td></tr>`:'').join('')
return `<main class="desk"><aside>${brand}<small>租赁运营</small>${titles.map((t,i)=>B(I(i?'building':'cal')+t,`section=${i};query='';render()`,section===i?'active':'')).join('')}<div class="bottom">杭州站　·　运营中心</div></aside>
<div class="work"><div class="bar">租赁运营　 /　 ${titles[section]}<span><i>林</i>林悦　·　管理员</span></div>
<div class="content"><div class="row"><h2>${titles[section]}</h2><small>2026 年 12 月 17 日　星期四</small></div>
${section?'':`<div class="metrics">${status.map((v,i)=>B(`<i>${I(['time','cal','check','close'][i])}</i><div>${v}<strong>${orders.filter(r=>r.s===i).length}</strong></div>`,`tab=${i};render()`,'s'+i)).join('')}</div>`}
<div class="panel"><div class="row">${section?'<b>全部房源</b>':`<div class="tabs">${['全部预约',...status].map((t,i)=>B(t,`tab=${i-1};render()`,tab===i-1?'on':'')).join('')}</div>`}
<form class="search" onsubmit="event.preventDefault();query=this.kw.value.trim();render()">${I('search')}<input type="search" name="kw" value="${esc(query)}" placeholder="${section?'搜索小区或区域':'搜索小区、姓名或手机号'}"><button>查询</button></form></div>
<table><thead><tr>${(section?['房源','区域','方式','租金','状态','操作']:['预约房源','预约人','看房时间','状态','操作']).map(v=>`<th>${v}</th>`).join('')}</tr></thead><tbody>${rows}</tbody></table><small>共 ${rows.split('<tr>').length-1} 条记录</small></div></div></div>
${o?`<div class="shade" onclick="drawer=null;render()"></div><div class="drawer"><div class="row"><h2>预约详情</h2>${B(I('close'),'drawer=null;render()')}</div><small>预约编号　AP${o.id}</small>${pic(o.h)}<h3>${houses[o.h][0]} · ${houses[o.h][2]}</h3>${badge(o.s)}<p>看房时间　　${o.date}</p><p>预约人　　　${o.name}</p><p>联系电话　　${o.phone}</p><p>备注　　　　${o.note||'无'}</p>${o.s<2?B('取消预约',`change(${drawer},3)`)+B(o.s?'完成看房':'确认预约',`change(${drawer},${o.s+1})`,'primary'):''}</div>`:''}</main>`
}
function render(keep=false){
 let data=keep&&$('#booking')?new FormData($('#booking')):null;let y=$('.scroll')?.scrollTop||0
 $('#switch').innerHTML=['租客小程序','网页管理端'].map((t,i)=>B(t,`admin=!!${i};drawer=null;if(!admin&&down.has(h)&&['book','detail'].includes(page))page='home';render()`,admin===!!i?'active':'')).join('')
 $('#stage').innerHTML=admin?desktop():mobile()
 if(data&&$('#booking'))for(let [k,v] of data)$('#booking').elements[k].value=v; if(!admin) $('.scroll').scrollTop=keep?y:page==='dialog'?99999:0
 document.querySelectorAll('.heart').forEach(e=>e.setAttribute('aria-label','收藏或取消收藏'))
}
render()

