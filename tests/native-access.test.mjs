import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createApi} from '../lib/server/service.mjs';
import {testDatabase} from './helpers/d1.mjs';

function client(api){let cookie='';return async(path,body,method=body?'POST':'GET')=>{const r=await api(new Request('http://localhost/api/'+path,{method,headers:{cookie,'content-type':'application/json','idempotency-key':crypto.randomUUID()},body:body?JSON.stringify(body):undefined}));if(r.headers.get('set-cookie'))cookie=r.headers.get('set-cookie').split(';')[0];return {status:r.status,body:await r.json()};};}
const register=(c,email)=>c('auth/register',{name:'Native access test',email,password:'Native access password 2026!'});
test('native manager cookie sessions preserve per-child grants and cannot turn a read grant into a policy write',async()=>{
 const api=createApi(testDatabase()),owner=client(api),teacher=client(api);await register(owner,'owner@native.test');await register(teacher,'teacher@native.test');
 await owner('families',{name:'Native test'});const a=(await owner('children',{name:'A',age:9})).body,b=(await owner('children',{name:'B',age:11})).body;
 const family=(await owner('bootstrap')).body.family.id;
 const invite=await owner('caregivers',{name:'Teacher',email:'teacher@native.test',role:'teacher',childId:a.id,permissions:['child.read','usage.read'],schedule:{start:'00:00',end:'00:00',days:[0,1,2,3,4,5,6]},expiresAt:Date.now()+86400000});
 assert.equal(invite.status,201);await teacher('invitations/accept',{token:invite.body.token});
 assert.equal((await teacher('bootstrap?familyId='+family)).status,403);
 await owner('caregivers/'+invite.body.inviteId+'/approve',{});
 const boot=await teacher('bootstrap?familyId='+family);assert.equal(boot.status,200);assert.deepEqual(boot.body.childPermissions[a.id].sort(),['child.read','usage.read']);assert.equal(boot.body.childPermissions[b.id],undefined);
 assert.equal((await teacher('children/'+a.id+'?familyId='+family,{name:'Changed',age:9},'PUT')).status,403);
 assert.equal((await teacher('pairing?familyId='+family,{childId:b.id})).status,403);
 assert.equal((await teacher('caregivers?familyId='+family,{name:'Escalation'})).status,403);
 await owner('caregivers/'+invite.body.inviteId+'/revoke',{});assert.equal((await teacher('bootstrap?familyId='+family)).status,403);
});
test('device bearer cannot become a manager session and outside-schedule invitations cannot read data',async()=>{
 const api=createApi(testDatabase()),owner=client(api),care=client(api);await register(owner,'owner2@native.test');await register(care,'care@native.test');await owner('families',{name:'Schedule test'});
 const child=(await owner('children',{name:'Child',age:10})).body,family=(await owner('bootstrap')).body.family.id;
 const day=new Intl.DateTimeFormat('en-US',{timeZone:'Asia/Ho_Chi_Minh',weekday:'short'}).format(Date.now());const today=['Sun','Mon','Tue','Wed','Thu','Fri','Sat'].indexOf(day);
 const invite=await owner('caregivers',{name:'Care',email:'care@native.test',role:'caregiver',childId:child.id,permissions:['location.read'],schedule:{start:'00:00',end:'00:00',days:[(today+2)%7]},expiresAt:Date.now()+86400000});
 await care('invitations/accept',{token:invite.body.token});await owner('caregivers/'+invite.body.inviteId+'/approve',{});assert.equal((await care('bootstrap?familyId='+family)).status,403);
 const pair=(await owner('pairing',{childId:child.id})).body;
 const enrolled=await api(new Request('http://localhost/api/device/enroll',{method:'POST',body:JSON.stringify({code:pair.code,name:'Native emulator',platform:'Android'})}));const device=await enrolled.json();
 const denied=await api(new Request('http://localhost/api/bootstrap',{headers:{authorization:'Bearer '+device.token}}));assert.equal(denied.status,401);
 const reused=await api(new Request('http://localhost/api/device/enroll',{method:'POST',body:JSON.stringify({code:pair.code,name:'Other device',platform:'Android'})}));assert.notEqual(reused.status,201);
});
test('only manager policy controls sharing and device heartbeat cannot override it',async()=>{
 const api=createApi(testDatabase()),owner=client(api);await register(owner,'sharing-owner@native.test');await owner('families',{name:'Parent authority'});
 const child=(await owner('children',{name:'Child',age:10})).body;const pair=(await owner('pairing',{childId:child.id})).body;
 const response=await api(new Request('http://localhost/api/device/enroll',{method:'POST',body:JSON.stringify({code:pair.code,name:'Phone',platform:'Android'})}));const device=await response.json();
 assert.equal(device.policy.sharingEnabled,true);
 const saved=await owner('devices/'+device.deviceId+'/policy',{expectedVersion:1,policy:{...device.policy,sharingEnabled:false}},'PUT');assert.equal(saved.status,200);assert.equal(saved.body.policy.sharingEnabled,false);
 const heartbeat=await api(new Request('http://localhost/api/device/heartbeat',{method:'POST',headers:{authorization:'Bearer '+device.token},body:JSON.stringify({capabilities:{usage:'supported'},sharingActive:true,sharingEnabled:true,battery:70,installedApps:[{packageId:'private.app',name:'Private'}]})}));assert.equal(heartbeat.status,200);
 const snapshot=(await owner('bootstrap')).body;const current=snapshot.records.find(r=>r.kind==='device');assert.equal(current.data.sharingActive,false);assert.equal(current.data.installedApps,undefined);assert.equal(current.data.battery,undefined);
 const events=await api(new Request('http://localhost/api/device/events',{method:'POST',headers:{authorization:'Bearer '+device.token},body:JSON.stringify({events:[{eventId:'paused-event',kind:'usage',capturedAt:Date.now(),payload:{packageId:'private.app',minutes:5}}]})}));assert.equal(events.status,403);
 const legacyPolicy={...saved.body.policy,dailyLimitMinutes:90};delete legacyPolicy.sharingEnabled;
 const edited=await owner('devices/'+device.deviceId+'/policy',{expectedVersion:2,policy:legacyPolicy},'PUT');assert.equal(edited.status,200);assert.equal(edited.body.policy.sharingEnabled,false,'an older manager editing quota must preserve the parent pause');
 const policy=await api(new Request('http://localhost/api/device/policy',{headers:{authorization:'Bearer '+device.token}}));assert.equal((await policy.json()).sharingEnabled,false);
 const unpair=await api(new Request('http://localhost/api/device/unpair',{method:'POST',headers:{authorization:'Bearer '+device.token},body:'{}'}));assert.equal(unpair.status,403);
});
