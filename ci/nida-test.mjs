import {strict as assert} from 'node:assert';
import {evaluate} from '../nida/evaluate.mjs';
const sample={ram:{total:100,available:null},battery:{temperatureC:null},cpu:{loadPct:null},
  scan:{state:'partial',oldLargeCount:1,duplicateBytes:10},volumes:[{total:100,free:null,id:'d'}],vram:[]};
assert.deepEqual(evaluate([sample]),[]);
const samples=[1,2,3].map(timeMs=>({...sample,timeMs,ram:{total:100,available:5},cpu:{loadPct:91},
  battery:{temperatureC:43},scan:{...sample.scan,state:'complete'},
  volumes:[{id:'d',total:4000000000,free:timeMs===3?5:3000000000}],
  vram:[{adapter:'gfx',usedBytes:95,budgetBytes:100}]}));
assert.deepEqual(evaluate(samples).map(a=>a.rule).sort(),['copies','cpu','disk','growth','heat','old','ram','vram']);
console.log('NIDA: unknown measurements skipped, eight rules passed');
