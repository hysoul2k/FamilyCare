import {test} from 'node:test';
import assert from 'node:assert/strict';
import {testDatabase} from './helpers/d1.mjs';
import {createApi} from '../lib/server/service.mjs';

function client(api){let cookie='';return async(path,body,method=body?'POST':'GET')=>{
 const r=await api(new Request('http://localhost/api/'+path,{method,headers:{cookie,'content-type':'application/json',origin:'http://localhost'},body:body===undefined?undefined:JSON.stringify(body)}));
 if(r.headers.get('set-cookie'))cookie=r.headers.get('set-cookie').split(';')[0];return {status:r.status,body:await r.json()};
};}
async function setup(){const db=testDatabase(),api=createApi(db),owner=client(api),member=client(api);
 await owner('auth/register',{name:'Owner',email:'owner@test.dev',password:'test password 123456'});
 await member('auth/register',{name:'Member',email:'member@test.dev',password:'test password 123456'});
 const family=(await owner('families',{name:'Family'})).body;
 const child=(await owner('children',{name:'First',age:9})).body;
 return {db,api,owner,member,family,child};
}
const enroll=(api,code)=>api(new Request('http://localhost/api/device/enroll',{method:'POST',body:JSON.stringify({code,name:'Independent child app',platform:'Android'})}));
const schedule={start:'00:00',end:'00:00',days:[0,1,2,3,4,5,6]};
async function invite(s,role,permissions,childId=s.child.id){
 const r=await s.owner('caregivers',{name:'Member',email:'member@test.dev',role,childId,permissions,schedule,expiresAt:Date.now()+86400000});
 assert.equal(r.status,201);assert.equal((await s.member('invitations/accept',{token:r.body.token})).status,200);
 assert.equal((await s.owner('caregivers/'+r.body.inviteId+'/approve',{})).status,200);return r.body;
}
test('manager issues readable pairing code and independent child can enter grouped lowercase code once',async()=>{
 const s=await setup(),p=await s.owner('pairing',{childId:s.child.id});
 assert.equal(p.status,201);assert.match(p.body.code,/^[A-HJ-NP-Z2-9]{12}$/);
 assert.equal(p.body.serverUrl,'http://localhost');assert.equal(p.body.enrollUrl,'http://localhost/api/device/enroll');
 assert.match(p.body.pairingId,/^[a-f0-9]{64}$/);
 const grouped=p.body.code.toLowerCase().match(/.{4}/g).join(' – ');
 const first=await enroll(s.api,grouped);assert.equal(first.status,201);const device=await first.json();assert.ok(device.token);
 assert.equal((await enroll(s.api,p.body.code)).status,409);
 assert.equal((await s.owner('bootstrap')).body.records.find(r=>r.id===device.deviceId).data.pairingId,p.body.pairingId);
});
test('expired pairing codes cannot enroll and legacy long codes remain compatible',async()=>{
 const s=await setup(),p=(await s.owner('pairing',{childId:s.child.id})).body;
 s.db.sqlite.prepare('UPDATE pairings SET expires_at=?').run(Date.now()-1);
 assert.equal((await enroll(s.api,p.code)).status,409);
 const {digest}=await import('../lib/server/auth.mjs'),legacy='a'.repeat(64);
 s.db.sqlite.prepare('INSERT INTO pairings(token_hash,family_id,child_id,expires_at) VALUES(?,?,?,?)').run(digest(legacy),s.family.id,s.child.id,Date.now()+600000);
 assert.equal((await enroll(s.api,legacy)).status,201);
});
test('pairing endpoint throttles repeated guesses',async()=>{
 const s=await setup();for(let i=0;i<10;i++)assert.equal((await enroll(s.api,'ABCDEFGH2345')).status,409);
 assert.equal((await enroll(s.api,'ABCDEFGH2345')).status,429);
});
for(const role of ['teacher','babysitter'])test(role+' is explicitly named, scoped to child and cannot obtain control rights',async()=>{
 const s=await setup();
 const blocked=await s.owner('caregivers',{name:'Member',email:'member@test.dev',role,childId:s.child.id,permissions:['command.lock'],schedule,expiresAt:Date.now()+86400000});assert.equal(blocked.status,400);
 const invitation=await invite(s,role,['child.read','location.read']);
 const b=(await s.member('bootstrap?familyId='+s.family.id)).body;
 assert.equal(b.role,role);assert.deepEqual(b.childPermissions[s.child.id],['child.read','location.read']);
 assert.equal((await s.member('pairing?familyId='+s.family.id,{childId:s.child.id})).status,403);
 assert.equal((await s.member('export?familyId='+s.family.id,{})).status,403);
 await s.owner('caregivers/'+invitation.inviteId+'/revoke',{});
 assert.equal((await s.member('bootstrap?familyId='+s.family.id)).status,403);
});
test('parent permissions stay separate for each child and permit profile editing only where granted',async()=>{
 const s=await setup(),second=(await s.owner('children',{name:'Second',age:7})).body;
 await invite(s,'parent',['child.read','child.write','device.enroll']);await invite(s,'parent',['child.read'],second.id);
 const b=(await s.member('bootstrap?familyId='+s.family.id)).body;
 assert.deepEqual(b.childPermissions[second.id],['child.read']);
 assert.equal((await s.member('pairing?familyId='+s.family.id,{childId:second.id})).status,403);
 assert.equal((await s.member('children/'+s.child.id+'?familyId='+s.family.id,{name:'Updated',age:10},'PUT')).status,200);
 assert.equal((await s.member('children/'+second.id+'?familyId='+s.family.id,{name:'Wrong',age:10},'PUT')).status,403);
 assert.equal((await s.owner('bootstrap')).body.records.find(r=>r.id===s.child.id).data.name,'Updated');
});
test('delegated pairing permission can confirm its device without gaining access to policy',async()=>{
 const s=await setup();await invite(s,'parent',['child.read','device.enroll']);
 const p=await s.member('pairing?familyId='+s.family.id,{childId:s.child.id});assert.equal(p.status,201);
 const enrolled=await enroll(s.api,p.body.code);assert.equal(enrolled.status,201);const d=await enrolled.json();
 const b=(await s.member('bootstrap?familyId='+s.family.id)).body;
 const device=b.records.find(r=>r.id===d.deviceId);assert.ok(device);
 assert.equal(device.data.pairingId,p.body.pairingId);assert.equal(device.data.policy,undefined);
});
