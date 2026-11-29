import {test} from 'node:test';
import assert from 'node:assert/strict';
import {startManagerLive} from '../lib/manager-live.mjs';

const pause=ms=>new Promise(r=>setTimeout(r,ms));
async function until(check){for(let i=0;i<100;i++){if(check())return;await pause(5);}assert.fail('live client did not reach expected state');}
class Source {
 static instances=[];
 constructor(url){this.url=url;this.handlers={};this.closed=false;Source.instances.push(this);}
 addEventListener(name,fn){this.handlers[name]=fn;}
 emit(name,data){this.handlers[name]?.({data:JSON.stringify(data)});}
 close(){this.closed=true;}
}
function environment(){const doc=new EventTarget();doc.visibilityState='visible';const win=new EventTarget();return {doc,win};}

test('live client coalesces rapid changes, never overlaps refresh and stops callbacks after disposal',async()=>{
 Source.instances=[];const {doc,win}=environment();let calls=0,active=0,max=0,release;
 const states=[];
 const stop=startManagerLive({url:'/api/live?familyId=f',EventSourceImpl:Source,documentTarget:doc,windowTarget:win,reconcileMs:60000,
  onState:s=>states.push(s.mode),refresh:async()=>{calls++;max=Math.max(max,++active);if(calls===1)await new Promise(r=>{release=r;});active--;}});
 try{
  const source=Source.instances[0];source.emit('ready',{revision:'r1'});await until(()=>calls===1);
  for(let i=0;i<5;i++)source.emit('change',{revision:'r'+(i+2)});
  assert.equal(calls,1);release();await until(()=>calls===2);assert.equal(max,1);assert.ok(states.includes('live'));
  stop();source.emit('change',{revision:'after-stop'});win.dispatchEvent(new Event('focus'));await pause(15);assert.equal(calls,2);assert.equal(source.closed,true);
 }finally{release?.();stop();}
});
test('SSE failure uses revision fallback and visibility pause resumes with a new stream',async()=>{
 Source.instances=[];const {doc,win}=environment();let calls=0,fetches=0;const states=[];
 const stop=startManagerLive({url:'/api/live?familyId=f',EventSourceImpl:Source,documentTarget:doc,windowTarget:win,pollMs:10,reconnectMs:5000,reconcileMs:60000,
  refresh:async()=>{calls++;},onState:s=>states.push(s.mode),fetcher:async()=>{fetches++;return Response.json({revision:'fallback-'+fetches});}});
 try{
  const source=Source.instances[0];source.onerror();await until(()=>fetches>0&&calls>0);assert.ok(states.includes('polling'));
  doc.visibilityState='hidden';doc.dispatchEvent(new Event('visibilitychange'));const prior=fetches;await pause(30);assert.equal(fetches,prior);assert.ok(states.includes('paused'));
  doc.visibilityState='visible';doc.dispatchEvent(new Event('visibilitychange'));assert.equal(Source.instances.length,2);
  Source.instances[1].emit('ready',{revision:'resumed'});await until(()=>states.at(-1)==='live');
 }finally{stop();}
});
test('expired live access closes stream and refreshes permissions once',async()=>{
 Source.instances=[];const {doc,win}=environment();let calls=0;const states=[];
 const stop=startManagerLive({url:'/api/live',EventSourceImpl:Source,documentTarget:doc,windowTarget:win,refresh:async()=>{calls++;},onState:s=>states.push(s.mode)});
 try{const source=Source.instances[0];source.emit('access',{status:403});await until(()=>calls===1);assert.equal(source.closed,true);assert.ok(states.includes('access'));}
 finally{stop();}
});
test('access recovery retries after failed bootstrap and successful reconciliation restores live mode',async()=>{
 Source.instances=[];const {doc,win}=environment();let calls=0,clears=0;const states=[];
 const stop=startManagerLive({url:'/api/live',EventSourceImpl:Source,documentTarget:doc,windowTarget:win,pollMs:10,reconcileMs:10,refresh:async()=>{calls++;return calls>1;},onAccess:()=>{clears++;},onState:s=>states.push(s.mode)});
 try{
  Source.instances[0].emit('access',{status:403});await until(()=>calls>=2);assert.equal(clears,1);
  doc.visibilityState='hidden';doc.dispatchEvent(new Event('visibilitychange'));const before=calls;await pause(25);assert.equal(calls,before);
  doc.visibilityState='visible';doc.dispatchEvent(new Event('visibilitychange'));await until(()=>calls>before);
 }finally{stop();}
 Source.instances=[];calls=0;states.length=0;
 const another=startManagerLive({url:'/api/live',EventSourceImpl:Source,documentTarget:doc,windowTarget:win,reconcileMs:10,refresh:async()=>{calls++;return calls>1;},onState:s=>states.push(s.mode)});
 try{Source.instances[0].emit('ready',{revision:'stable'});await until(()=>states.includes('offline'));await until(()=>calls>1&&states.at(-1)==='live');}finally{another();}
});
