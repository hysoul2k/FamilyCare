import {execFileSync} from 'node:child_process';
import {randomBytes} from 'node:crypto';
import {mkdir} from 'node:fs/promises';
import assert from 'node:assert/strict';
const base=process.env.MANAGER_TEST_SERVER||'http://127.0.0.1:5173';
const adb=process.env.ADB_PATH||'C:/Users/huy/AppData/Local/Android/Sdk/platform-tools/adb.exe';
const serial=process.env.ANDROID_SERIAL||'emulator-5554';
assert.ok(serial.startsWith('emulator-'),'Native UI test requires a disposable emulator');
const email=`native-manager-${Date.now()}@integration.test`,password=randomBytes(20).toString('hex'),familyName=`Gia đình kiểm thử ${Date.now()}`;
let cookie='',registered=false,created=false;
let careCookie='',careRegistered=false;
const careEmail=`native-care-${Date.now()}@integration.test`;
async function api(path,body,method=body?'POST':'GET'){
 // execFileSync pauses this test client's event loop while Android runs.
 // Do not reuse sockets that may have expired during that pause.
 const response=await fetch(base+'/api/'+path,{method,headers:{cookie,'content-type':'application/json',connection:'close'},body:body?JSON.stringify(body):undefined,signal:AbortSignal.timeout(30000)}).catch(e=>{throw new Error('HTTP '+path+' failed',{cause:e});});
 if(response.headers.get('set-cookie'))cookie=response.headers.get('set-cookie').split(';')[0];const data=await response.json();assert.ok(response.ok,path+': '+JSON.stringify(data));return data;
}
async function careApi(path,body){const res=await fetch(base+'/api/'+path,{method:'POST',headers:{cookie:careCookie,'content-type':'application/json',connection:'close'},body:JSON.stringify(body)});if(res.headers.get('set-cookie'))careCookie=res.headers.get('set-cookie').split(';')[0];const data=await res.json();assert.ok(res.ok,path+': '+JSON.stringify(data));return data;}
try{
 const health=await fetch(base+'/api/health',{headers:{connection:'close'}});assert.equal((await health.json()).database,'SQLite/Android-local','Run against scripts/android-backend.mjs --test, not a real remote family database');
 await api('auth/register',{name:'Phụ huynh kiểm thử',email,password});registered=true;
 await api('families',{name:familyName});created=true;const child=await api('children',{name:'An · Kiểm thử',age:10,school:'Hồ sơ kiểm thử emulator'});
 const pair=await api('pairing',{childId:child.id});
 const enroll=await fetch(base+'/api/device/enroll',{method:'POST',headers:{connection:'close'},body:JSON.stringify({code:pair.code,name:'Điện thoại kiểm thử',platform:'Android'})});assert.equal(enroll.status,201);const device=await enroll.json();
 const request=await fetch(base+'/api/device/time-requests',{method:'POST',headers:{authorization:'Bearer '+device.token,connection:'close'},body:JSON.stringify({minutes:15,reason:'Con muốn hoàn thành bài học · kiểm thử'})});assert.equal(request.status,201);
 const output=execFileSync(adb,['-s',serial,'shell','am','instrument','-w','-r','-e','email',email,'-e','password',password,'vn.familycare.parent.test/vn.familycare.parent.ManagerInstrumentation'],{encoding:'utf8',timeout:150000,windowsHide:true});
 assert.ok(output.includes('packaged UI passed')&&output.includes('INSTRUMENTATION_CODE: -1'),output);
 const after=await api('bootstrap');assert.ok(after.records.some(r=>r.kind==='time_request'&&r.data.status==='approved'));
 await mkdir('outputs',{recursive:true});
 for(const screen of ['manager-overview','manager-requests','manager-device','manager-family'])execFileSync(adb,['-s',serial,'pull',`/sdcard/Android/data/vn.familycare.parent/files/${screen}.png`,`outputs/native-${screen}.png`],{windowsHide:true,stdio:'ignore'});
 console.log(output.trim());console.log('Live backend: native approval verified; screenshots saved.');
 await careApi('auth/register',{name:'Người xem kiểm thử',email:careEmail,password});careRegistered=true;
 const invite=await api('caregivers',{email:careEmail,name:'Người xem kiểm thử',role:'teacher',childId:child.id,permissions:['child.read','device.read','usage.read'],schedule:{start:'00:00',end:'00:00',days:[0,1,2,3,4,5,6]},expiresAt:Date.now()+86400000});
 await careApi('invitations/accept',{token:invite.token});await api(`caregivers/${invite.inviteId}/approve`,{});
 const readOnly=execFileSync(adb,['-s',serial,'shell','am','instrument','-w','-r','-e','email',careEmail,'-e','password',password,'-e','readonly','true','vn.familycare.parent.test/vn.familycare.parent.ManagerInstrumentation'],{encoding:'utf8',timeout:150000,windowsHide:true});
 assert.ok(readOnly.includes('session expiry passed')&&readOnly.includes('INSTRUMENTATION_CODE: -1'),readOnly);console.log(readOnly.trim());
}finally{
 if(created)await api('delete-data',{confirm:familyName});
 if(registered)await api('auth/delete-account',{password});
 if(careRegistered)await careApi('auth/delete-account',{password});
}
