import {readFileSync} from 'node:fs';
const config=JSON.parse(readFileSync(new URL('./policy.json',import.meta.url),'utf8'));
export function evaluate(samples) {
  const sample=samples.at(-1);
  if(!sample) return [];
  const {limits:t,rules,safety}=config;
  const tips=[];
  function add(rule,resourceId='device') {
    if(!safety.exclusions.resources.includes(resourceId))
      tips.push({rule,resourceId,...rules[rule]});
  }
  const recent=samples.slice(-t.consecutive);
  const sustained=fn=>recent.length===t.consecutive && recent.every((v,i)=>fn(v)&&(!i||v.timeMs>recent[i-1].timeMs));
  if(sustained(s=>s.ram.total>0&&s.ram.available!=null&&s.ram.available/s.ram.total<t.ramAvailableRatio))add('ram');
  if(sustained(s=>s.cpu.loadPct>=t.cpuPct))add('cpu');
  if(sample.battery.temperatureC>=t.batteryC)add('heat');
  for(const a of sample.vram)if(a.budgetBytes>0&&a.usedBytes!=null&&a.usedBytes/a.budgetBytes>=t.vramRatio)add('vram',a.adapter);
  const previous=samples.slice(0,-1).reverse().find(s=>s.scan.state==='complete');
  for(const v of sample.volumes) {
    if(v.free==null||!v.total)continue;
    if(v.free/v.total<=t.diskFreeRatio)add('disk',v.id);
    const old=previous?.volumes.find(p=>p.id===v.id&&p.total===v.total);
    if(sample.scan.state==='complete'&&old?.free!=null&&sample.timeMs>previous.timeMs&&
      sample.timeMs-previous.timeMs<=t.windowMs&&old.free-v.free>=t.growthBytes)add('growth',v.id);
  }
  if(sample.scan.state==='complete') {
    if(sample.scan.duplicateBytes>0)add('copies');
    if(sample.scan.oldLargeCount>0)add('old');
  }
  return tips;
}
