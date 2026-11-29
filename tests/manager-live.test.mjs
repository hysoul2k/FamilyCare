import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createApi} from '../lib/server/service.mjs';
import {testDatabase} from './helpers/d1.mjs';

function client(api){let cookie='';return {get cookie(){return cookie;},async send(path,body,method=body?'POST':'GET',token){
 const result=await api(new Request('http://localhost/api/'+path,{method,headers:{cookie,'content-type':'application/json','idempotency-key':crypto.randomUUID(),...(token?{authorization:'Bearer '+token}:{})},body:body?JSON.stringify(body):undefined}));
 if(result.headers.get('set-cookie'))cookie=result.headers.get('set-cookie').split(';')[0];return {status:result.status,body:await result.json()};
}};}
async function setup(t){const db=testDatabase();t.after(()=>db.sqlite.close());const api=createApi(db,{liveInterval:10}),owner=client(api),other=client(api);
 await owner.send('auth/register',{name:'Live Owner',email:'owner@live.test',password:'Live test password 123!'});
 await other.send('auth/register',{name:'Other',email:'other@live.test',password:'Live test password 123!'});
 const family=(await owner.send('families',{name:'Live test'})).body,child=(await owner.send('children',{name:'Child',age:10})).body;
 const pair=(await owner.send('pairing',{childId:child.id})).body,device=(await owner.send('device/enroll',{code:pair.code,name:'Android live test'})).body;
 return {db,api,owner,other,family,child,device};}

test('manager revision changes after child requests, SOS, heartbeat and policy but contains no private data',async t=>{
 const s=await setup(t);let revision=(await s.owner.send('revision')).body.revision;
 assert.match(revision,/^[a-f0-9]{64}$/);
 for(const [path,body] of [['time-requests',{minutes:5,reason:'private child request'}],['sos',{message:'private SOS'}],['heartbeat',{capabilities:{app_block:'supported'},sharingActive:true}]]){
  assert.ok((await s.owner.send('device/'+path,body,'POST',s.device.token)).status<300);
  const next=await s.owner.send('revision');assert.equal(next.status,200);assert.notEqual(next.body.revision,revision);revision=next.body.revision;
  assert.ok(!JSON.stringify(next.body).includes('private'));
 }
 const policy={...s.device.policy,dailyLimitMinutes:90};
 assert.equal((await s.owner.send('devices/'+s.device.deviceId+'/policy',{expectedVersion:1,policy},'PUT')).status,200);
 assert.notEqual((await s.owner.send('revision')).body.revision,revision);
});
test('live revisions reject another family, expired session and revoked sharing grants',async t=>{
 const s=await setup(t);
 assert.equal((await s.other.send('revision?familyId='+s.family.id)).status,403);
 const invitation=(await s.owner.send('caregivers',{name:'Other',email:'other@live.test',role:'teacher',childId:s.child.id,permissions:['child.read','alerts.read'],schedule:{start:'00:00',end:'00:00',days:[0,1,2,3,4,5,6]},expiresAt:Date.now()+600000})).body;
 await s.other.send('invitations/accept',{token:invitation.token});await s.owner.send('caregivers/'+invitation.inviteId+'/approve',{});
 assert.equal((await s.other.send('revision?familyId='+s.family.id)).status,200);
 await s.owner.send('caregivers/'+invitation.inviteId+'/revoke',{});
 assert.equal((await s.other.send('revision?familyId='+s.family.id)).status,403);
 await s.owner.send('auth/logout',{});assert.equal((await s.owner.send('revision')).status,401);
});
test('failed mutation leaves revision unchanged and revision failure does not turn committed request into failure',async t=>{
 const s=await setup(t),initial=await s.owner.send('revision');assert.equal(initial.status,200);const before=initial.body.revision;
 assert.equal((await s.owner.send('device/time-requests',{minutes:20,reason:'invalid'},'POST',s.device.token)).status,400);
 assert.equal((await s.owner.send('revision')).body.revision,before);
 const base=s.db.prepare.bind(s.db);
 s.db.prepare=sql=>{if(sql.startsWith('INSERT INTO service_state')&&sql.includes('ON CONFLICT'))throw Error('revision temporarily unavailable');return base(sql);};
 assert.equal((await s.owner.send('device/time-requests',{minutes:15,reason:'Committed once'},'POST',s.device.token)).status,201);
 s.db.prepare=base;
 assert.equal((await s.owner.send('bootstrap')).body.records.filter(r=>r.kind==='time_request').length,1);
});
test('SSE emits change without private payload then closes on logout, and cancel releases stream',async t=>{
 const s=await setup(t),controller=new AbortController();t.after(()=>controller.abort());
 const result=await s.api(new Request('http://localhost/api/live?familyId='+s.family.id,{headers:{cookie:s.owner.cookie},signal:controller.signal}));
 assert.equal(result.status,200);assert.match(result.headers.get('content-type'),/text\/event-stream/);
 const reader=result.body.getReader();const read=async()=>new TextDecoder().decode((await reader.read()).value);
 assert.match(await read(),/event: ready/);
 await s.owner.send('device/sos',{message:'private SOS text'},'POST',s.device.token);
 const event=await read();assert.match(event,/event: change/);assert.ok(!event.includes('private SOS text'));
 await s.owner.send('auth/logout',{});assert.match(await read(),/event: access/);
 assert.equal((await reader.read()).done,true);await reader.cancel();
});
