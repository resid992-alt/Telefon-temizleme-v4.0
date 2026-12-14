'use strict';
const $=id=>document.getElementById(id), root=$('page'), na='Mövcud deyil';
const pages={home:'Ana panel',clean:'Ağıllı təmizləmə',deep:'Dərin analiz',dup:'Təkrar fayllar',monitor:'Sistem monitoru',plan:'Planlaşdırma',recover:'Bərpa mərkəzi',safe:'Təhlükəsizlik',settings:'Ayarlar',more:'Bütün bölmələr'};
const icons={
 home:'M3 10l9-7 9 7v10H3z M9 20v-7h6v7',
 clean:'M4 9V4h5 M15 4h5v5 M20 15v5h-5 M9 20H4v-5 M3 12h18',
 deep:'M16 16l5 5 M18 10a8 8 0 1 1-16 0 8 8 0 1 1 16 0',
 dup:'M8 8h13v13H8z M4 16H3V3h13v1',
 monitor:'M2 12h5l3-8 4 16 3-8h5',
 plan:'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0 M12 6v6l4 2',
 recover:'M3 10a9 9 0 1 1 2 8 M3 4v6h6 M12 8v5h4',
 safe:'M12 2l9 4v5c0 5-4 9-9 11-5-2-9-6-9-11V6z M8 12l3 3 5-6',
 settings:'M3 6h6m4 0h8M3 18h11m4 0h3M3 12h2m4 0h12 M9 4h4v4H9z M5 10h4v4H5z M14 16h4v4h-4z',
 more:'M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z'
};
const labels={large:'Böyük fayllar',old:'Köhnə endirmələr',temp:'Müvəqqəti fayllar',apk:'APK faylları',chat:'Mesajlaşma mediası',empty:'Boş qovluqlar'};
const states={done:'Tamamlandı · verilən giriş daxilində',limit:'Natamam · limitə çatdı',paused:'Natamam · dayandırılıb',memory:'Natamam · RAM azdır',partial:'Natamam · oxunmayan və ya məhdud nəticələr',denied:'İcazə tələb olunur',changed:'Giriş dəyişdi',running:'Yoxlanılır',error:'Natamam · xəta'};
let page='home',filter='',offset=0,token=0,timer=null,busy=false;
function el(tag,text,cls) {
 const n=document.createElement(tag);
 if(text!=null)n.textContent=String(text);
 if(cls)n.className=cls;
 return n;
}
function svg(tag,attrs) {
 const n=document.createElementNS('http://www.w3.org/2000/svg',tag);
 Object.keys(attrs).forEach(k=>n.setAttribute(k,attrs[k]));
 return n;
}
function icon(name) {
 const s=svg('svg',{width:22,height:22,viewBox:'0 0 24 24',fill:'none',stroke:'currentColor','stroke-width':1.8,'stroke-linecap':'round','stroke-linejoin':'round','aria-hidden':'true'});
 s.append(svg('path',{d:icons[name]})); return s;
}
function box(cls,...nodes) {const n=el('div',null,cls); n.append(...nodes); return n}
function card(title,...nodes) {const n=el('section');if(title)n.append(el('h2',title));n.append(...nodes);root.append(n);return n}
function btn(text,fn,cls='',ic='') {
 const n=el('button',null,cls);
 if(ic)n.append(icon(ic)); if(text)n.append(document.createTextNode(text));
 n.onclick=fn; return n;
}
function act(action,args={}) {Guardian.act(action,JSON.stringify(args)); if(action==='scan'||action==='stop')setTimeout(refresh,180)}
function action(label,op,id,cls) {return btn(label,()=>act(op,{id}),cls)}
function replaceContent(target,...children){
 target.textContent='';
 for(const child of children)target.appendChild(child);
}
function row(title,value,cls) {return box('row',el('span',title),el('strong',value==null?na:value,cls))}
function note(t,cls){return el('p',t,cls)}
function bytes(n){
 if(n==null||n<0)return na;
 let i=0; while(n>=1024&&i<4){n/=1024;i++}
 return (i===0?n.toString():n.toFixed(n<10?2:1))+' '+['B','KiB','MiB','GiB','TiB'][i];
}
const dt=n=>n?new Date(n).toLocaleString('az-AZ'):na;
const val=(n,u)=>n==null?na:n+u;
function go(key,category='',pos=0){
 page=key;filter=category;offset=pos;
 replaceContent(root,note('Oxunur…'));
 window.scrollTo(0,0); tabs(); refresh();
}
function tabs(){
 replaceContent($('tabs'));
 for(const [key,label] of Object.entries({home:'Ana',clean:'Təmizlik',dup:'Təkrar',monitor:'Monitor',more:'Menyu'})) {
  const active=key===page||(page==='deep'&&key==='clean')||(key==='more'&&!['home','clean','deep','dup','monitor'].includes(page));
  $('tabs').append(btn(label,()=>go(key),active?'active':'',key));
 }
}
function menu(keys) {
 const g=box('grid');
 for(const k of keys) g.append(btn(pages[k],()=>go(k),'',k));
 root.append(g);
}
function refresh(){
 clearTimeout(timer);
 if(!document.hidden) Guardian.request(++token,page,filter,offset);
}
document.addEventListener('visibilitychange',refresh);
function receive(seq,payload){
 if(seq!==token)return;
 const d=JSON.parse(payload);
 if(d.error){replaceContent(root,note('Məlumat oxunmadı.'),btn('Təkrar yoxla',refresh));return}
 busy=d.busy;
 document.documentElement.dataset.theme=d.theme;
 replaceContent(root,el('h1',pages[page]));
 if(page==='home')home(d);
 if(['clean','deep','dup'].includes(page))files(d);
 if(page==='monitor')monitor(d);
 if(page==='plan')plan(d);
 if(page==='recover')recovery(d);
 if(page==='more')menu(Object.keys(pages).slice(0,-1));
 if(page==='safe'||page==='settings')settings(d);
 if(busy&&!['plan','settings','safe','recover'].includes(page))timer=setTimeout(refresh,1300);
 else if(page==='home'||page==='monitor'&&!filter)timer=setTimeout(refresh,12000);
}
function meter(label,total,avail,color) {
 const pct=total&&avail!=null?Math.round(100*(1-avail/total)):null;
 const s=svg('svg',{viewBox:'0 0 120 120'});
 for(const c of ['var(--line)',color]){
  if(pct==null&&c===color)continue;
  s.append(svg('circle',{cx:60,cy:60,r:49,fill:'none',stroke:c,'stroke-width':9,'stroke-linecap':'round',
    transform:'rotate(-90 60 60)','stroke-dasharray':c===color?3.07876*pct+' 309':'none'}));
 }
 return box('',box('meter',s,box('',el('b',val(pct,'%')),el('small',label))),el('small',avail==null?na:bytes(avail)+' boş'));
}
function scan(d){
 const s=d.scan, st=d.stats, resume=s&&!s.ended&&!d.stale;
 const n=card(null,box('line',el('b',busy?'Skan gedir':d.stale?'Giriş dəyişib':s?states[s.state]:'İlk yoxlama',busy?'good':''),
   el('span',busy&&s?(s.phase==='hash'?'MƏZMUN':'SİYAHI'):'LOKAL','badge')));
 if(s&&!d.stale){
  n.append(note(dt(s.started)),row('Baxılan girişlər',s.seen),row('İndeks',st.n+' · '+bytes(st.bytes)));
  if(s.errors)n.append(note('Tam oxunmayan girişlər və ya müqayisələr · '+s.errors,'warn'));
  if(busy){
   const p=el('progress');if(s.phase==='hash'&&st.n){p.max=st.n;p.value=st.hashed||0}
   n.append(p); if(p.hasAttribute('value'))n.append(note('Yoxlanıb '+p.value+' / '+st.n));
  }
 }
 if(!d.access.roots.length&&!d.access.audio&&d.access.visual==='none'){
  n.append(note('Yoxlama üçün media və ya qovluq seçin.'),btn('Girişi seç',()=>go('safe'),'primary','safe'));
 }else n.append(btn(busy?'Skanı dayandır':resume?'Davam et':s&&s.state==='partial'?'Yenidən yoxla':'Skanı başlat',()=>act(busy?'stop':'scan'),'primary','clean'));
 if(d.paused)n.append(note('Avtomatik skan fasilədədir. Əl ilə skan fasiləni bitirir.'));
}
function home(d){
 const m=d.sample;
 const hero=card(null,box('line',el('b','Resurs istifadəsi'),el('span','CANLI','badge')),
  box('grid meters',meter('Yaddaş',m.disk,m.free,'var(--green)'),meter('RAM',m.ram,m.available,'var(--blue)')),
  el('hr'),row('Batareya',val(m.battery,'%')+' · '+val(m.temp,' °C'),m.temp>=42?'warn':''),row('Enerji',m.charge));
 hero.className='hero';
 if(m.thermal>=3)hero.append(note('Sistemin istilik vəziyyəti yüksəkdir. Ağır yoxlamaya fasilə verin.','warn'));
 scan(d);menu(['clean','deep','recover','plan']);
 if(d.advice.length)root.append(el('h2','Lokal qaydalar'));
 for(const a of d.advice)card(a.why,note(a.benefit),row('Risk',a.risk,'warn'),a.code==='copies'?note('Artıq nüsxələr · '+bytes(d.copies)):el('span'));
}
function pager(more){
 const n=box('wrap');if(offset)n.append(btn('Əvvəlki',()=>go(page,filter,Math.max(0,offset-20))));
 if(more)n.append(btn('Növbəti',()=>go(page,filter,offset+20)));root.append(n);
}
function tags(f){return f.tags.split(',').filter(Boolean).map(x=>labels[x]).join(' · ')||'Digər'}
function files(d){
 scan(d);
 if(page==='dup'){
  const same=filter!=='similar';
  card('Məzmun müqayisəsi',box('wrap',btn('Tam eyni',()=>go('dup'),same?'selected':''),
    btn('Oxşar şəkillər',()=>go('dup','similar'),same?'':'selected')),
    note(same?'Ölçü və SHA-256 eynidir. Hər qrupdan bir nüsxə saxlamaqla nəzəri qənaət · '+bytes(d.copies):
     'dHash fərqi ən çox 4 bitdir. Oxşarlıq eyniliyi sübut etmir. Cütləri ayrıca yoxlayın.'));
 }else{
  const grid=box('grid');
  for(const k of Object.keys(labels)){
   const t=d.totals[k], b=btn(labels[k],()=>go(page,k),filter===k?'selected':'');
   b.append(el('span',t.n+' · '+(t.n?bytes(t.bytes):'—')));grid.append(b);
  }
  root.append(grid);
  card('Skanın əhatəsi',note('Böyük fayl ≥100 MiB. Köhnə endirmə ≥30 gün dəyişməyib. Kateqoriyalar üst-üstə düşə bilər. Həcmlər aşkar edilmiş fayllara aiddir.'),
    box('wrap',btn('Hamısı',()=>go(page)),btn('Təkrarlar',()=>go('dup')),btn('Girişi seç',()=>go('safe'))));
  if(page==='deep')card('Əlavə mənbələr',note('Mesajlaşma mediası üçün icazəli media qovluğunu seçin. Android bəzi qovluqları məhdudlaşdırır. Boş qovluqlar yalnız göstərilir.'),
    box('wrap',action('Qovluq','folder'),action('Fayllar','document'),action('Sistem yaddaşı','storage')));
 }
 if(!d.items.length)root.append(note('Bu görünüşdə fayl yoxdur.'));
 let last='';
 d.items.slice(0,20).forEach((f,i)=>{
  if(page==='dup'&&filter==='similar'&&i%2===0)root.append(el('b','Cüt '+((offset+i)/2+1)+' · '+f.distance+' bit','good'));
  if(page==='dup'&&filter!=='similar'&&f.digest!==last){last=f.digest;root.append(el('b','SHA-256 · '+last.slice(0,16)+'…','good'))}
  const folder=f.mime==='vnd.android.document/directory';
  const n=card(f.name,note(f.path),row('Həcm',bytes(f.bytes)),note(tags(f)));
  if(page==='deep')n.append(note(f.mime+' · '+dt(f.modified)));
  if(f.blocked||f.original)n.append(note(f.original?'Qorunan orijinal':'İstisna siyahısında','good'));
  const buttons=box('wrap');
  if(!folder)buttons.append(action('Önizlə','preview',f.id));
  if(!f.blocked){
   if(!folder)buttons.append(action('Qoru','protect',f.id));
   if(folder||f.path.includes('/'))buttons.append(action('Qovluğu qoru','protectFolder',f.id));
  }
  if(f.original||page==='dup')buttons.append(action(f.original?'Seçimi götür':'Orijinal saxla',f.original?'unlock':'original',f.id));
  if(f.canTrash&&!busy)buttons.append(action(f.media?'Zibil qutusuna':'Seyfə köçür','trash',f.id,'danger'));
  else if(!f.blocked&&!f.original&&!busy)n.append(note('Yalnız baxış. Təhlükəsiz köçürmə əlçatan deyil.'));
  n.append(buttons);
 });
 pager(d.items.length>20);
}
function chart(samples,key,total,color){
 const s=svg('svg',{viewBox:'0 0 300 80',class:'plot',preserveAspectRatio:'none'});
 const list=samples.slice(-48);
 let path='',prev=false;
 for(let i=0;i<list.length;i++){
  const m=list[i]; if(!m[total]||m[key]==null){prev=false;continue}
  const x=i*298/Math.max(1,list.length-1)+1,y=3+74*m[key]/m[total];
  path+=(prev?' L':' M')+x+' '+y;prev=true;
  s.append(svg('circle',{cx:x,cy:y,r:2,fill:color}));
 }
 s.append(svg('path',{d:path,stroke:color,'stroke-width':2,fill:'none'}));return s;
}
function monitor(d){
 const m=d.sample;
 for(const [label,k,a,color] of [['RAM','ram','available','var(--blue)'],['Daxili yaddaş','disk','free','var(--green)']]){
  const list=m.history.slice(-48), first=list[0];
  const n=card(label,row('Ümumi',bytes(m[k])),row('İstifadədə',bytes(m[k]&&m[a]!=null?m[k]-m[a]:null)),row('Boş',bytes(m[a])));
  if(first&&list.length>1){
   n.append(chart(m.history,a,k,color),note('İstifadə faizi · '+list.length+' ölçmə · '+dt(first.time)+' – '+dt(list[list.length-1].time)));
   if(m[a]!=null&&first[a]!=null)n.append(row('Boş yerdə dəyişiklik',(m[a]>=first[a]?'+':'−')+bytes(Math.abs(m[a]-first[a]))));
  }else n.append(note('Tarixçə üçün ən az iki ölçmə lazımdır.'));
 }
 card('Enerji və sistem',row('Batareya',val(m.battery,'%')),row('Vəziyyət',m.charge),row('Batareya temperaturu',val(m.temp,' °C'),m.temp>=42?'warn':''),
 row('İstilik səviyyəsi',['Normal','Yüngül','Orta','Yüksək','Kritik','Fövqəladə','Sönmə'][m.thermal]),
 row('CPU · əlçatan nüvə',m.cores),row('CPU temperaturu',val(m.cpuTemp,' °C')),
 row('Bu tətbiqin CPU yükü',m.cpuLoad==null?na:m.cpuLoad.toFixed(1)+'%'),
 note('Prosesin CPU vaxtı bir nüvəyə görə ölçülür. Bir neçə nüvədə 100%-i keçə bilər.'),
 row('Şəbəkə',m.network),btn('Yenilə',refresh));
 const n=card('Tətbiqlərin yaddaşı',note('Başqa tətbiqlərin qorunan keşini səssiz silmək olmur. Ayarlarda “Yaddaş və keş” bölməsini açın. Məlumatları silməyin.'));
 if(!m.usage)n.append(note('Digər görünən tətbiqlərin statistikası üçün istifadə icazəsi lazımdır.'),action('İstifadə icazəsi','usage'));
 if(!d.apps)n.append(btn('Siyahını göstər',()=>go('monitor','apps')));
 else for(const a of d.apps.sort((x,y)=>(y.total||0)-(x.total||0)).slice(offset,offset+20)){
  card(a.name,note(a.pkg),row('Ümumi',bytes(a.total)),row('Keş',bytes(a.cache)),btn('Sistem ayarları',()=>act('app',{pkg:a.pkg})));
 }
 if(d.apps)pager(d.apps.length>offset+20);
}
function plan(d){
 const m=el('input');m.type='number';m.min=15;m.max=43200;m.value=d.minutes;
 const check=el('input');check.type='checkbox';check.checked=d.charging;
 const label=el('label');label.append(check,' Yalnız şarj zamanı');
 const save=enabled=>{
  const minutes=Number(m.value);
  if(!Number.isInteger(minutes)||minutes<15||minutes>43200){m.reportValidity();return}
  act('plan',{enabled,minutes,charging:check.checked});
 };
 card(d.enabled?(d.paused?'Skan fasilədədir':'Plan aktivdir'):'Plan söndürülüb',
 box('wrap',btn('Gündəlik',()=>m.value=1440),btn('Həftəlik',()=>m.value=10080)),
 note('Fərdi interval · 15–43 200 dəqiqə'),m,label,
 note('Android batareya və boş yer az olduqda işi təxirə salır. Ekran sönülü olanda Doze gecikdirə bilər. Telefon sönəndə işləmir. Avtomatik silmə yoxdur.'),
 btn('Planı aktivləşdir',()=>save(true),'primary'),box('wrap',btn('Planı dayandır',()=>save(false)),btn(d.paused?'Skanı davam etdir':'Skanı dayandır',()=>act(d.paused?'scan':'stop'))));
 const n=card('Son yoxlamalar');
 for(const r of d.runs)n.append(row(dt(r.started),states[r.state]+' · '+r.seen));
}
function recovery(d){
 card('Saxlanma müddəti',note('Burada bu versiyanın əməliyyatları göstərilir. Media üçün son tarixi Android təyin edir. Seyfdə avtomatik silmə yoxdur. Tətbiq və ya məlumatları silinsə, lokal nüsxələr itir. Zibil qutusuna köçürmə boşaldılmış yer sayılmır.'));
 if(!d.items.length)root.append(note('Bərpa qeydi yoxdur.'));
 for(const f of d.items.slice(0,20)){
  const system=['media','pending'].includes(f.state);
  const n=card(f.name,note(f.path),note(dt(f.at)+' · '+tags(f)),row('Həcm',bytes(f.bytes)));
  n.append(row(system?'Sistem müddəti':'Lokal seyf',system?dt(f.expires):({copying:'Natamam nüsxə',vault:'Saxlanılır',restored:'Bərpa edilib'})[f.state]));
  const a=box('wrap');
  if(system)a.append(action('Yoxla','recheck',f.id));
  if(['media','vault'].includes(f.state))a.append(action('Bərpa et','restore',f.id));
  if(f.state!=='pending')a.append(action('Birdəfəlik sil','purge',f.id,'danger'));
  n.append(a);
 }
 const log=card('Əməliyyat tarixçəsi');
 for(const e of d.events.slice(0,20)) log.append(el('hr'),el('b',({trash:'Köçürmə',restore:'Bərpa',purge:'Birdəfəlik silmə'})[e.op]||e.op),note(e.path),note(dt(e.at)+' · '+bytes(e.bytes)+' · '+tags(e)),note(e.result));
 pager(d.items.length>20||d.events.length>20);
}
function settings(d){
 if(page==='settings'){
  const t=box('wrap');
  for(const [theme,name] of Object.entries({dark:'Qaranlıq',light:'İşıqlı',amoled:'AMOLED'}))t.append(btn(name,()=>act('theme',{theme}),d.theme===theme?'selected':''));
  card('Görünüş',t);menu(['safe','plan','recover','monitor']);
  card('Təmiz Telefon PRO · 5.0',note('Lokal qaydalar və cihaz göstəriciləri. İnternet icazəsi yoxdur. Sistem və təhlükəsizlik tətbiqləri dayandırılmır.'),action('Tətbiqin ayarları','app'));return;
 }
 card('Girişə nəzarət',row('Şəkil və video',({full:'Tam',partial:'Qismən',none:'İcazə yoxdur'})[d.access.visual]),
 row('Audio',d.access.audio?'İcazə var':'İcazə yoxdur'),note('MediaStore əsas daxili yaddaşdakı icazəli medianı oxuyur. Daha dar seçim üçün konkret fayl və ya qovluq əlavə edin.'),
 box('wrap',action('Şəkil və video','visual'),action('Audio','audio'),action('Qovluq','folder'),action('Fayllar','document'),action('Sistem icazələri','app')));
 const g=card('Seçilmiş mənbələr');
 d.access.roots.forEach((path,i)=>g.append(note(path),btn('Girişi ləğv et',()=>act('release',{uri:d.grants[i]}))));
 if(!d.grants.length)g.append(note('Hələ mənbə əlavə edilməyib.'));
 const n=card('İstisnalar',note('Sistem, məxfi açar və ehtiyat qovluqları üçün daxili məhdudiyyətlər var. Fayl siyahısında əlavə qoruma seçin.'));
 for(const x of d.excluded)n.append(note(x.path),btn('Qorumanı götür',()=>act('unprotect',{path:x.path})));
 n.append(btn('Fayllara bax',()=>go('deep'),'primary'));
}
$('brand').append(icon('safe'));
const settingsButton=btn('',()=>go('settings'),'','settings');
settingsButton.setAttribute('aria-label','Ayarlar');$('actions').append(settingsButton);
tabs();refresh();
