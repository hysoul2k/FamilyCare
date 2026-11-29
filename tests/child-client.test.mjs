import {test} from 'node:test';
import assert from 'node:assert/strict';
import {testDatabase} from './helpers/d1.mjs';
import {createApi} from '../lib/server/service.mjs';

async function setup(){
 const db=testDatabase(),api=createApi(db);let cookie='';
 const owner=async(path,body)=>{const r=await api(new Request('http://localhost/api/'+path,{method:body?'POST':'GET',headers:{cookie,'content-type':'application/json'},body:body?JSON.stringify(body):undefined}));if(r.headers.get('set-cookie'))cookie=r.headers.get('set-cookie').split(';')[0];return r.json();};
 await owner('auth/register',{name:'Child client test',email:'child-client@test.dev',password:'test password 123456'});
 await owner('families',{name:'Test'});const child=await owner('children',{name:'Test child',age:9}),pair=await owner('pairing',{childId:child.id});
 const enrolled=await api(new Request('http://localhost/api/device/enroll',{method:'POST',body:JSON.stringify({code:pair.code,name:'Test Android',platform:'Android'})})),device=await enrolled.json();
 const send=async(path,body)=>{const r=await api(new Request('http://localhost/api/device/'+path,{method:body?'POST':'GET',headers:{authorization:'Bearer '+device.token,'content-type':'application/json'},body:body?JSON.stringify(body):undefined}));return {status:r.status,body:await r.json()};};
 return {db,owner,send,device};
}
test('heartbeat persists explicit sharing state and rejects invalid values',async()=>{
 const s=await setup();try{
 assert.equal((await s.send('heartbeat',{capabilities:{location:'temporarily_unavailable'},sharingActive:false})).status,200);
 const data=(await s.owner('bootstrap')).records.find(r=>r.id===s.device.deviceId).data;
 assert.equal(data.sharingActive,false);
 assert.equal((await s.send('heartbeat',{capabilities:{},sharingActive:'yes'})).status,400);
 }finally{s.db.sqlite.close();}
});
test('time request retry remains idempotent when three pending requests exist',async()=>{
 const s=await setup();try{
 const request={minutes:15,reason:'Con cần hoàn thành bài',clientRequestId:crypto.randomUUID()};
 const first=await s.send('time-requests',request);assert.equal(first.status,201);
 for(let i=0;i<2;i++)assert.equal((await s.send('time-requests',{...request,clientRequestId:crypto.randomUUID()})).status,201);
 const retry=await s.send('time-requests',request);assert.equal(retry.status,200);assert.equal(retry.body.id,first.body.id);
 assert.equal((await s.send('time-requests',{...request,clientRequestId:crypto.randomUUID()})).status,429);
 assert.equal((await s.send('time-requests',{minutes:20,reason:'test'})).status,400);
 }finally{s.db.sqlite.close();}
});
test('protected device cannot bypass parent approval by calling unpair directly',async()=>{
 const s=await setup();try{
 assert.equal((await s.send('heartbeat',{capabilities:{uninstall_protection:'supported'},uninstallProtection:'enabled'})).status,200);
 assert.equal((await s.send('unpair',{})).status,409);
 assert.equal((await s.send('policy')).status,200);
 assert.equal((await s.send('heartbeat',{capabilities:{uninstall_protection:'supported'},uninstallProtection:'disabled'})).status,200);
 assert.equal((await s.send('unpair',{})).status,409,'a client cannot clear its own approval requirement by a heartbeat');
 }finally{s.db.sqlite.close();}
});
test('heartbeat exposes actual app state separately from requested policy and rejects invalid app state',async()=>{
 const s=await setup();try{
 const heartbeat={capabilities:{app_block:'supported'},managementMode:'device_owner',appStatePolicyVersion:1,protectedPackages:['com.android.settings'],appStates:[{packageId:'com.zing.zalo',state:'blocked',protected:false}]};
 assert.equal((await s.send('heartbeat',heartbeat)).status,200);
 const device=(await s.owner('bootstrap')).records.find(r=>r.id===s.device.deviceId).data;
 assert.equal(device.managementMode,'device_owner');assert.equal(device.appStates[0].state,'blocked');assert.ok(device.appStateAt>0);
 assert.equal((await s.send('heartbeat',{...heartbeat,appStates:[{packageId:'com.zing.zalo',state:'pretend_locked'}]})).status,400);
 }finally{s.db.sqlite.close();}
});
test('web child location does not imply support for remote location command',async()=>{
 const s=await setup();try{
 await s.send('heartbeat',{capabilities:{location:'supported',location_refresh:'unsupported'}});
 const request=await s.owner('devices/'+s.device.deviceId+'/commands',{type:'REFRESH_LOCATION'});
 assert.match(request.message,/chưa hỗ trợ|chưa cấp quyền/);
 }finally{s.db.sqlite.close();}
});
