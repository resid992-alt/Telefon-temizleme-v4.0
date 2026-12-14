'use strict';
const $=id=>document.getElementById(id), root=$('page'), na='Mövcud deyil';
const pages={home:'Ana panel',clean:'Təmizlik',deep:'Dərin analiz',dup:'Təkrar fayllar',monitor:'Monitor',plan:'Avtomatik yoxlama',recover:'Bərpa mərkəzi',safe:'Təhlükəsizlik',settings:'Ayarlar',ram:'RAM optimallaşdırma',cache:'Keş və yaddaş'};
const selected=new Set();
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
 for(const [key,label] of Object.entries({home:'Ana',clean:'Təmizlik',monitor:'Monitor',settings:'Ayarlar'})) {
  const active=key===page||key==='clean'&&['deep','dup','cache','recover'].includes(page)||key==='monitor'&&page==='ram'||key==='settings'&&['safe','plan'].includes(page);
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
 if(page==='ram'||page==='cache')center(d);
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
 const pageKey=label==='RAM'?'ram':'cache';
 const n=btn('',()=>go(pageKey),'gauge');
 n.id=pageKey+'-gauge';
 n.setAttribute('aria-label',pages[pageKey]+' · '+val(pct,'%')+' · '+bytes(avail)+' boş');
 n.append(box('meter',s,box('',el('b',val(pct,'%')),el('small',label))),el('small',avail==null?na:bytes(avail)+' boş'),el('span',label==='RAM'?'RAM-a bax ›':'Keşə bax ›','good'));
 return n;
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
 if(m.battery!=null&&m.battery<20)hero.append(note('Batareya zəifdir. Planlı iş təxirə salına bilər.','warn'));
 hero.append(btn('Təhlükəsiz optimallaşdır',optimize,'primary','safe'),note('Yalnız bu tətbiqin yaddaş və ikon keşi təmizlənir.'));
 if(d.operations.length)showResult(d.operations[d.operations.length-1]);
 const status=d.paused?'Fasilə':d.enabled?'Aktiv':'Sönülüdür';
 const n=card('Avtomatik yoxlama',row('Plan',status),note(d.stage));
 if(d.enabled&&!d.paused)n.append(row('Təxmini növbəti',dt(d.next)));
 n.append(btn('Planı idarə et',()=>go('plan')));
 if(d.busy)scan(d);
 if(d.advice.length)root.append(el('h2','Lokal qaydalar'));
 for(const a of d.advice)card(a.why,note(a.benefit),row('Risk',a.risk,'warn'),a.code==='copies'?note('Artıq nüsxələr · '+bytes(d.copies)):el('span'));
}
function pager(more){
 const n=box('wrap');if(offset)n.append(btn('Əvvəlki',()=>go(page,filter,Math.max(0,offset-20))));
 if(more)n.append(btn('Növbəti',()=>go(page,filter,offset+20)));root.append(n);
}
function tags(f){return f.tags.split(',').filter(Boolean).map(x=>labels[x]).join(' · ')||'Digər'}
function files(d){
 if(page==='clean'){
  scan(d);
  const grid=box('grid');
  for(const [key,label,name] of [['cache','Tətbiq keşi','clean'],['deep','Dərin analiz','deep'],['dup','Təkrar fayllar','dup'],['recover','Bərpa mərkəzi','recover']]){
   const b=btn(label,()=>go(key),'',name);
   if(key==='dup')b.append(el('small',bytes(d.copies)+' · nəzəri qənaət'));
   grid.append(b);
  }
  for(const key of Object.keys(labels)){
   const t=d.totals[key],b=btn(labels[key],()=>go('deep',key));
   b.append(el('small',t.n+' · '+(t.n?bytes(t.bytes):'—')));grid.append(b);
  }
  root.append(grid);
  root.append(note('Dərin analiz bütün əlçatan faylları göstərir. Kateqoriyalar üst-üstə düşə bilər.'));
  return;
 }
 root.append(btn('‹ Təmizlik',()=>go('clean')));
 if(d.busy||!d.scan||d.stale||d.scan.state!=='done')scan(d);
 if(page==='dup'){
  const same=filter!=='similar';
  card('Məzmun müqayisəsi',box('wrap',btn('Tam eyni',()=>go('dup'),same?'selected':''),
    btn('Oxşar şəkillər',()=>go('dup','similar'),same?'':'selected')),
    note(same?'Ölçü və SHA-256 eynidir. Hər qrupdan bir nüsxə saxlamaqla nəzəri qənaət · '+bytes(d.copies):
     'dHash fərqi ən çox 4 bitdir. Oxşarlıq eyniliyi sübut etmir. Cütləri ayrıca yoxlayın.'));
 }else{
  if(filter)root.append(el('h2',labels[filter]));
  if(!filter)card('Əlavə mənbələr',note('Mesajlaşma mediası üçün icazəli media qovluğunu seçin. Android bəzi qovluqları məhdudlaşdırır. Boş qovluqlar yalnız göstərilir.'),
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
 const n=card('Oyun öncəsi yoxlama',row('Boş RAM',bytes(m.available)),row('Batareya',val(m.battery,'%')));
 if(m.temp>=42||m.thermal>=3)n.append(note('İstilik yüksəkdir. Ağır oyunu təxirə salın.','warn'));
 if(m.available!=null&&m.ram&&m.available/m.ram<0.1)n.append(note('Əlçatan RAM 10%-dən azdır.','warn'));
 if(m.free!=null&&m.disk&&m.free/m.disk<=0.1)n.append(note('Diskdə yer azdır.','warn'));
 if(m.battery!=null&&m.battery<20)n.append(note('Enerji səviyyəsi aşağıdır.','warn'));
 n.append(note('Bu ölçmələr oyun sürətinə zəmanət vermir.'),btn('RAM mərkəzi',()=>go('ram')));
 historyPanel(d);
}
function optimize(){
 act('optimize');
 if(page==='cache')go('home');
}
function showResult(r){
 const n=card(r.kind+' · '+dt(r.at));
 if(r.pkg){
  n.append(note(r.pkg),row('Əvvəlki keş',bytes(r.cacheBefore)),row('Sonrakı keş',bytes(r.cacheAfter)),
   note('Android ölçüləri gec yeniləyə bilər. Fərq təmizləmə təsdiqi sayılmır.'));
 }else{
  n.append(row('Silinmiş öz keşi',bytes(r.removed)),row('Boş RAM · əvvəl',bytes(r.before)),row('Boş RAM · sonra',bytes(r.after)),
    row('Tətbiq PSS · əvvəl',bytes(r.pssBefore)),row('Tətbiq PSS · sonra',bytes(r.pssAfter)),
    note(r.stopped?'Əməliyyat dayandırılıb.':'RAM fərqinə sistem və digər tətbiqlər də təsir edir.'));
 }
}
function historyPanel(d){
 const n=card('Təmizləmə tarixçəsi');
 if(!d.operations.length)n.append(note('Hələ qeyd yoxdur.'));
 for(const r of d.operations.slice().reverse()){
  n.append(row(dt(r.at),r.pkg?r.kind:bytes(r.removed)),note(r.pkg||r.kind));
 }
}
function center(d){
 const r=page==='ram',a=d.center,m=d.sample;
 const top=card(r?'Operativ yaddaş':'Yaddaş icmalı');
 if(r){
  top.append(row('Ümumi',bytes(m.ram)),row('İstifadədə',bytes(m.ram&&m.available!=null?m.ram-m.available:null)),row('Əlçatan',bytes(m.available)),
  btn('Öz resurslarını boşalt',optimize,'primary'),note('Yalnız Təmiz Telefon tətbiqinin keşi. Başqa proseslər dayandırılmır.'));
  const live=card('Android-in göstərdiyi proseslər',note('Sistem siyahını məhdudlaşdıra bilər. Keşlənmiş proses mütləq işlək deyil.'));
  if(!a.processes.length)live.append(note(na));
  for(const p of a.processes)live.append(row(p.name,p.state));
 }else{
  top.append(row('Daxili yaddaş',bytes(m.disk)),row('Boş yer',bytes(m.free)),row('Keşi ölçülən tətbiqlər',a.count),
   row('Ölçülən keş',bytes(a.bytes)),row('Silinə bilən öz ikon keşi',bytes(a.owned)),
   box('wrap',action('Hamısını yoxla','checkApps'),btn('Öz keşimi təmizlə',optimize)),note('Digər tətbiqlərdə “Yaddaş və keş” → “Keşi təmizlə” seçin. “Məlumatları sil” seçməyin.'));
  if(a.global)top.append(action('Android keş dialoqu','allCache'));
  else top.append(note('Ümumi sistem təmizliyi əlçatan deyil. Bütün yaddaşa giriş istənmir.'));
  if(a.queue.length){
   card('Keş növbəsi · '+a.queue.length,note(a.queue[0]),note('Hər tətbiqi özünüz təsdiqləyin. Geri qayıtdıqda keş yenidən ölçülür.'),
    box('wrap',action('Ayarları aç','nextApp'),action('Növbəni ləğv et','cancelQueue')));
  }
 }
 if(d.operations.length)showResult(d.operations[d.operations.length-1]);
 const list=card(r?'Son istifadə':'Tətbiqlər');
 if(!m.usage)list.append(note('Digər tətbiqlərin statistikasına baxmaq üçün istifadə icazəsi verin.'),action('İstifadə icazəsi','usage'));
 if(r)list.append(note('Son istifadə cari proses vəziyyətini göstərmir. İstifadəsiz siyahısında son 30 gün üçün qeyd tapılmayıb.'));
 const options=r?{'1':'1 saat','6':'6 saat','24':'24 saat',unused:'İstifadəsiz',protected:'Qorunan',all:'Hamısı'}:{cache:'Keş',size:'Ümumi həcm',protected:'Qorunan'};
 const active=filter||(r?'1':'cache');
 const choices=box('wrap');
 for(const [key,label] of Object.entries(options))choices.append(btn(label,()=>go(page,key),key===active?'selected':''));
 list.append(choices);
 const queued=btn('',()=>{
  if(!selected.size)return;
  act('enqueue',{packages:Array.from(selected)});selected.clear();window.scrollTo(0,0);
 },'primary');
 function count(){queued.textContent='Növbəyə əlavə et · '+selected.size;queued.disabled=!selected.size}
 count();
 if(!r&&!a.queue.length)list.append(queued);
 if(!a.items.length)list.append(note(r&&!a.usageAvailable?'İstifadə məlumatı əlçatan deyil.':'Bu seçimdə qeyd yoxdur.'));
 for(const item of a.items){
  const pkg=item.pkg;
  const title=box('line');
  if(item.icon){const img=el('img');img.src='data:image/png;base64,'+item.icon;img.width=38;img.height=38;img.alt='';title.append(img)}
  title.append(el('b',item.name));
  const n=card(null,title,note(pkg));
  if(r)n.append(row('Son istifadə',dt(item.last)));
  else n.append(row('Keş',bytes(item.cache)),row('Ümumi həcm',bytes(item.total)));
  const actions=box('wrap');
  if(item.protected)n.append(note('Qorunur','good'));
  if(!item.own&&!item.fixed)actions.append(btn(item.protected?'İstisnanı götür':'Qoru',()=>{selected.delete(pkg);act('toggleApp',{pkg})}));
  if(r)actions.append(btn('Sistem ayarları',()=>act('app',{pkg})));
  if(!r&&!item.protected&&!item.own&&!a.queue.length){
   const select=el('input');select.type='checkbox';select.checked=selected.has(pkg);
   select.onchange=()=>{if(select.checked&&selected.size<40)selected.add(pkg);else{selected.delete(pkg);select.checked=false}count()};
   const label=el('label');label.append(select,' Seç');
   actions.append(label,btn('Fərdi təmizlə',()=>{act('enqueue',{packages:[pkg]});window.scrollTo(0,0)}));
  }
  n.append(actions);
 }
 pager(a.more);
}
function plan(d){
 const m=el('input');m.type='number';m.min=15;m.max=43200;m.value=d.minutes;
 const n=card(d.enabled?(d.paused?'Fasilədədir':'Plan aktivdir'):'Plan sönülüdür');
 const presets=box('wrap');
 for(const [minutes,name] of [[30,'30 dəq'],[60,'1 saat'],[120,'2 saat'],[180,'3 saat'],[360,'6 saat'],[720,'12 saat'],[1440,'Gündəlik'],[10080,'Həftəlik']])
  presets.append(btn(name,()=>m.value=minutes));
 n.append(presets,note('Fərdi interval · 15–43 200 dəqiqə'),m);
 function check(text,value){const b=el('input');b.type='checkbox';b.checked=value;const label=el('label');label.append(b,text);n.append(label);return b}
 const charge=check(' Yalnız şarj zamanı',d.charging);
 const low=check(' Yalnız boş yer 10% və ya az olduqda',d.onlyLow);
 const auto=check(' Öz ikon keşini avtomatik təmizlə',d.autoOwn);
 function save(enabled){
  const minutes=enabled?Number(m.value):d.minutes;
  if(!Number.isInteger(minutes)||minutes<15||minutes>43200){m.reportValidity();return}
  act('plan',{enabled,minutes,charging:charge.checked,onlyLow:low.checked,autoOwn:auto.checked});
 }
 n.append(note('Az enerji, yüksək temperatur və Doze zamanı yoxlama gecikə bilər. Telefon sönülü olduqda işləmir. Şəxsi fayllar avtomatik silinmir.'),
 btn('Planı saxla',()=>save(true),'primary'),box('wrap',btn('Planı söndür',()=>save(false)),btn(d.paused?'Davam et':'Fasilə',()=>act(d.paused?'scan':'stop'))));
 if(d.enabled&&!d.paused)n.append(row('Növbəti ≈',dt(d.next)));
 const log=card('Son yoxlamalar');
 for(const v of d.runs)log.append(row(dt(v.started),states[v.state]+' · '+v.seen));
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
  card('Görünüş',t);menu(['safe','plan']);
  const buttons=box('wrap');
  for(const [mode,name] of Object.entries({silent:'Səssiz',active:'İş zamanı',off:'Sönülü'}))
   buttons.append(btn(name,()=>act('notice',{mode}),mode===d.notice?'selected':''));
  const n=card('Bildiriş paneli',buttons,note('Səssiz rejim son ölçməni göstərir. Bildirişə toxunduqda Monitor açılır. “İndi təmizlə” yalnız öz ikon keşini silir.'));
  if(!d.canNotify&&d.notice!=='off')n.append(note('Bildiriş icazəsi tələb olunur.','warn'),action('Sistem ayarları','app'));
  card('Təmiz Telefon PRO · 5.1',note('Lokal qaydalar və cihaz göstəriciləri. İnternet icazəsi yoxdur. Sistem və təhlükəsizlik tətbiqləri dayandırılmır.'),action('Tətbiqin ayarları','app'));return;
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
