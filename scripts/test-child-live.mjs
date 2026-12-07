import {spawn,execFileSync} from 'node:child_process';
import {mkdir,writeFile} from 'node:fs/promises';
import assert from 'node:assert/strict';
import {randomBytes} from 'node:crypto';

const adb=process.env.ADB_PATH||'C:/Users/huy/AppData/Local/Android/Sdk/platform-tools/adb.exe',serial=process.env.ANDROID_SERIAL||'emulator-5554';
const adbRun=(...args)=>execFileSync(adb,['-s',serial,...args],{windowsHide:true,encoding:'utf8',timeout:30000});
const base=process.env.CHILD_TEST_SERVER||'http://127.0.0.1:5173';
const password=randomBytes(24).toString('hex'),familyName='Native child test '+Date.now();let cookie='',registered=false,created=false;
async function api(path,body){const res=await fetch(base+'/api/'+path,{method:body?'POST':'GET',headers:{cookie,'content-type':'application/json',connection:'close'},body:body?JSON.stringify(body):undefined,signal:AbortSignal.timeout(30000)});if(res.headers.get('set-cookie'))cookie=res.headers.get('set-cookie').split(';')[0];const data=await res.json();assert.ok(res.ok,path+': '+JSON.stringify(data));return data;}
await mkdir('outputs',{recursive:true});
try{
 await api('auth/register',{name:'Native child test',email:'native-child-'+Date.now()+'@integration.test',password});registered=true;
 await api('families',{name:familyName});created=true;
 const child=await api('children',{name:'Con kiểm thử emulator',age:10});
 const pair=await api('pairing',{childId:child.id});
 for(const permission of ['android.permission.ACCESS_FINE_LOCATION','android.permission.ACCESS_COARSE_LOCATION','android.permission.POST_NOTIFICATIONS'])adbRun('shell','pm','grant','vn.familycare.child',permission);
 adbRun('shell','appops','set','vn.familycare.child','GET_USAGE_STATS','allow');
 const proc=spawn(adb,['-s',serial,'shell','am','instrument','-w','-r','-e','suite','live','-e','server',process.env.CHILD_NATIVE_SERVER||'http://10.0.2.2:5173','-e','code',pair.code,'vn.familycare.child.test/vn.familycare.child.ChildInstrumentation'],{windowsHide:true});
 let output='';proc.stdout.on('data',c=>{output+=c;process.stdout.write(c)});proc.stderr.on('data',c=>{output+=c;process.stderr.write(c)});
 // Only the emulator receives these synthetic GPS fixes; no physical GPS claim is made.
 let gpsBusy=false;
 const gps=setInterval(()=>{if(gpsBusy)return;gpsBusy=true;const injection=spawn(adb,['-s',serial,'emu','geo','fix','106.7009','10.7769'],{windowsHide:true,stdio:'ignore'});const deadline=setTimeout(()=>injection.kill(),5000);injection.on('exit',()=>{clearTimeout(deadline);gpsBusy=false});injection.on('error',()=>{clearTimeout(deadline);gpsBusy=false});},1200);
 const timer=setTimeout(()=>proc.kill(),120000);
 try{await new Promise((resolve,reject)=>{proc.once('error',reject);proc.once('exit',resolve)});}finally{clearInterval(gps);clearTimeout(timer);}
 await writeFile('outputs/child-live-tests.log',output);
 assert.ok(output.includes('assertions passed')&&output.includes('INSTRUMENTATION_CODE: -1'),'native live instrumentation failed');
 const data=await api('bootstrap'),device=data.records.find(r=>r.kind==='device');assert.ok(device);
 assert.equal(device.data.sharingActive,true);assert.equal(device.data.capabilities.app_block,'enrollment_required');
 assert.ok(data.records.some(r=>r.kind==='time_request'&&r.data.minutes===5));
 assert.ok(data.records.some(r=>r.kind==='removal_request'));assert.ok(data.records.some(r=>r.kind==='alert'&&r.data.type==='sos'));
 assert.ok(data.events.some(e=>e.kind==='location'));assert.ok(data.events.some(e=>e.kind==='usage'&&e.payload.packageId==='com.android.settings'));
 assert.ok(data.events.filter(e=>e.kind==='location').every(e=>e.payload.mock===true&&typeof e.payload.provider==='string'),'emulator location provenance must survive backend storage');
 console.log('Live backend verified: Android enrollment, policy, usage, simulated GPS, SOS, time/removal requests, stopped-sharing heartbeat.');
 adbRun('shell','am','start','-n','vn.familycare.child/.MainActivity');
 await new Promise(r=>setTimeout(r,1500));
 adbRun('shell','screencap','-p','/sdcard/child-home.png');adbRun('pull','/sdcard/child-home.png','outputs/child-home.png');
 for(const [label,file,heading] of [['Quy tắc','rules','Thỏa thuận hôm nay'],['Gia đình','help','Con cần giúp đỡ'],['Thiết bị','settings','Thiết bị được ba mẹ quản lý']]){
  adbRun('shell','uiautomator','dump','/sdcard/child-ui.xml');const xml=adbRun('shell','cat','/sdcard/child-ui.xml');
  const node=[...xml.matchAll(/<node\b[^>]*>/g)].map(m=>m[0]).find(n=>(n.includes(`text="${label}"`)||n.includes(`content-desc="${label}"`))&&n.includes('clickable="true"'));
  assert.ok(node,'missing native navigation '+label);const bounds=node.match(/bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"/);assert.ok(bounds);
  adbRun('shell','input','tap',String(Math.round((+bounds[1]+ +bounds[3])/2)),String(Math.round((+bounds[2]+ +bounds[4])/2)));
  await new Promise(r=>setTimeout(r,700));adbRun('shell','uiautomator','dump','/sdcard/child-ui.xml');assert.ok(adbRun('shell','cat','/sdcard/child-ui.xml').includes(heading),'missing screen heading '+heading);
  adbRun('shell','screencap','-p',`/sdcard/child-${file}.png`);adbRun('pull',`/sdcard/child-${file}.png`,`outputs/child-${file}.png`);
 }
 console.log('Native navigation verified: home, rules, help, settings; screenshots saved.');
}finally{
 if(created)await api('delete-data',{confirm:familyName});
 if(registered)await api('auth/delete-account',{password});
 adbRun('shell','am','force-stop','vn.familycare.child');
 const cleanup=adbRun('shell','am','instrument','-w','-r','-e','suite','cleanup','vn.familycare.child.test/vn.familycare.child.ChildInstrumentation');
 assert.ok(cleanup.includes('cleanup passed')&&cleanup.includes('INSTRUMENTATION_CODE: -1'),cleanup);
 console.log('Disposable test family, account and native session cleaned up.');
}
