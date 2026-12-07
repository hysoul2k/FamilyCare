import {test} from 'node:test';
import assert from 'node:assert/strict';
import {testDatabase} from './helpers/d1.mjs';
import {createApi} from '../lib/server/service.mjs';

const password='Strong original password 123!';
const png='data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/lS0AAAAASUVORK5CYII=';
function client(api){let cookie='';return async(path,body,method=body===undefined?'GET':'POST')=>{
 const r=await api(new Request('http://localhost/api/'+path,{method,headers:{cookie,origin:'http://localhost','content-type':'application/json'},body:body===undefined?undefined:JSON.stringify(body)}));
 if(r.headers.get('set-cookie'))cookie=r.headers.get('set-cookie').split(';')[0];return {status:r.status,body:await r.json()};
};}
async function setup(){const db=testDatabase(),api=createApi(db),owner=client(api),other=client(api);
 await owner('auth/register',{name:'Owner',email:'owner@profile.test',password});await other('auth/register',{name:'Other',email:'other@profile.test',password});return {db,api,owner,other};
}
test('account profile and avatar persist across sessions and cannot modify another account',async()=>{
 const s=await setup();assert.equal((await s.owner('auth/profile',{displayName:'Nguyễn An',phone:'0901234567',avatar:png},'PUT')).status,200);
 const b=(await s.owner('bootstrap')).body;assert.equal(b.user.displayName,'Nguyễn An');assert.equal(b.user.avatar,png);assert.equal(b.user.phone,'0901234567');
 assert.equal((await s.other('bootstrap')).body.user.avatar,null);
 assert.equal((await s.other('auth/profile',{userId:b.user.userId,displayName:'Attacker',avatar:null},'PUT')).status,400);
 const another=client(s.api);await another('auth/login',{email:'owner@profile.test',password});assert.equal((await another('bootstrap')).body.user.avatar,png);
 await s.owner('auth/profile',{displayName:'Nguyễn An',phone:'',avatar:null},'PUT');assert.equal((await another('bootstrap')).body.user.avatar,null);
});
test('profile image validation rejects SVG, remote images, malformed and oversized data',async()=>{
 const s=await setup();for(const avatar of ['https://host.test/a.png','data:image/svg+xml;base64,PHN2Zz4=','data:image/png;base64,aGVsbG8=','data:image/jpeg;base64,'+'A'.repeat(230000)]){
  assert.equal((await s.owner('auth/profile',{displayName:'Owner',phone:'',avatar},'PUT')).status,400);
 }
});
test('changing password requires current password and revokes other sessions',async()=>{
 const s=await setup(),second=client(s.api);await second('auth/login',{email:'owner@profile.test',password});
 const next='A completely new password 456!';
 assert.equal((await s.owner('auth/password',{currentPassword:'Wrong password 123!',newPassword:next},'PUT')).status,401);
 assert.equal((await s.owner('auth/password',{currentPassword:password,newPassword:next},'PUT')).status,200);
 assert.equal((await second('bootstrap')).status,401);assert.equal((await s.owner('bootstrap')).status,200);
 const login=client(s.api);assert.equal((await login('auth/login',{email:'owner@profile.test',password})).status,401);assert.equal((await login('auth/login',{email:'owner@profile.test',password:next})).status,200);
});
test('child avatar and school details persist, reject forbidden edits and allow clearing',async()=>{
 const s=await setup();await s.owner('families',{name:'Family'});const child=(await s.owner('children',{name:'Child',age:10})).body;
 const profile={name:'Bé An',age:11,avatar:png,school:'Trường A',className:'6A',notes:'Liên hệ ba mẹ khi cần.'};
 assert.equal((await s.owner('children/'+child.id,profile,'PUT')).status,200);
 let stored=(await s.owner('bootstrap')).body.records.find(r=>r.id===child.id).data;assert.equal(stored.avatar,png);assert.equal(stored.school,'Trường A');assert.equal(stored.className,'6A');
 assert.notEqual((await s.other('children/'+child.id,profile,'PUT')).status,200);
 await s.owner('children/'+child.id,{...profile,avatar:null,school:''},'PUT');stored=(await s.owner('bootstrap')).body.records.find(r=>r.id===child.id).data;assert.equal(stored.avatar,null);assert.equal(stored.school,'');
});
test('owner renames family and device, other account cannot',async()=>{
 const s=await setup(),family=(await s.owner('families',{name:'Old family'})).body;
 assert.equal((await s.owner('families/'+family.id,{name:'New family'},'PUT')).status,200);assert.equal((await s.owner('bootstrap')).body.family.name,'New family');
 const child=(await s.owner('children',{name:'Child',age:9})).body,p=(await s.owner('pairing',{childId:child.id})).body;
 const d=(await s.other('device/enroll',{code:p.code,name:'Old device',platform:'Android'})).body;
 assert.equal((await s.owner('devices/'+d.deviceId,{name:'Điện thoại của An'},'PUT')).status,200);
 assert.equal((await s.owner('bootstrap')).body.records.find(r=>r.id===d.deviceId).data.name,'Điện thoại của An');
 assert.notEqual((await s.other('families/'+family.id,{name:'Wrong'},'PUT')).status,200);
});
test('delegated call-only access can select device without exposing policy or installed apps',async()=>{
 const s=await setup();await s.owner('families',{name:'Family'});const family=(await s.owner('bootstrap')).body.family;
 const child=(await s.owner('children',{name:'Child',age:9})).body,p=(await s.owner('pairing',{childId:child.id})).body;
 const device=(await s.other('device/enroll',{code:p.code,name:'Phone',platform:'Android'})).body;
 const heart=await s.api(new Request('http://localhost/api/device/heartbeat',{method:'POST',headers:{authorization:'Bearer '+device.token},body:JSON.stringify({battery:80,installedApps:[{packageId:'com.learn',name:'Learn'}],capabilities:{calls:'supported'}})}));assert.equal(heart.status,200);
 const inv=await s.owner('caregivers',{name:'Other',email:'other@profile.test',role:'parent',childId:child.id,permissions:['child.read','calls.read'],schedule:{start:'00:00',end:'00:00',days:[0,1,2,3,4,5,6]},expiresAt:Date.now()+86400000});
 assert.equal(inv.status,201);await s.other('invitations/accept',{token:inv.body.token});await s.owner('caregivers/'+inv.body.inviteId+'/approve',{});
 const b=(await s.other('bootstrap?familyId='+family.id)).body,d=b.records.find(r=>r.id===device.deviceId);assert.ok(d);assert.equal(d.data.policy,undefined);assert.equal(d.data.installedApps,undefined);
 assert.equal((await s.other('bootstrap?familyId='+family.id+'&deviceId='+device.deviceId)).status,200);
 const writeInvite=await s.owner('caregivers',{name:'Other',email:'other@profile.test',role:'parent',childId:child.id,permissions:['policy.write'],schedule:{start:'00:00',end:'00:00',days:[0,1,2,3,4,5,6]},expiresAt:Date.now()+86400000});
 await s.other('invitations/accept',{token:writeInvite.body.token});await s.owner('caregivers/'+writeInvite.body.inviteId+'/approve',{});
 const editable=(await s.other('bootstrap?familyId='+family.id)).body.records.find(r=>r.id===device.deviceId);assert.equal(editable.data.policy.version,1);assert.equal(editable.data.installedApps[0].packageId,'com.learn');
});
test('a grant without child.read cannot obtain school, care notes or child avatar',async()=>{
 const s=await setup();await s.owner('families',{name:'Family'});const family=(await s.owner('bootstrap')).body.family;
 const child=(await s.owner('children',{name:'Child',age:10,avatar:png,school:'Private school',className:'5A',notes:'Private care note'})).body;
 const inv=await s.owner('caregivers',{name:'Other',email:'other@profile.test',role:'parent',childId:child.id,permissions:['calls.read'],schedule:{start:'00:00',end:'00:00',days:[0,1,2,3,4,5,6]},expiresAt:Date.now()+86400000});
 await s.other('invitations/accept',{token:inv.body.token});await s.owner('caregivers/'+inv.body.inviteId+'/approve',{});
 const row=(await s.other('bootstrap?familyId='+family.id)).body.records.find(r=>r.id===child.id);assert.equal(row.data.name,'Child');
 for(const field of ['school','className','notes','avatar'])assert.equal(row.data[field],undefined,field+' must not be shared');
});
