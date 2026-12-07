import {createServer} from 'node:http';
import {spawn} from 'node:child_process';
import {mkdir,writeFile} from 'node:fs/promises';

// No fabricated telemetry enters Family Care: fault responses stay on this isolated local server.
const adb=process.env.ADB_PATH||'C:/Users/huy/AppData/Local/Android/Sdk/platform-tools/adb.exe';
const serial=process.env.ANDROID_SERIAL||'emulator-5554',suite=process.env.CHILD_NATIVE_SUITE;
let mode='normal',timeIds=new Set(),lastTimeId='',timeAttempts=0,ackCount=0,terminalResults=0,resultAttempts=0,eventPosts=0;
const policy={version:1,dailyLimitMinutes:120,timezone:'Asia/Ho_Chi_Minh',essentialPackages:[],blockedPackages:[],appLimits:{},schedules:[]};
const server=createServer(async(req,res)=>{
 try{
 const chunks=[];for await(const c of req)chunks.push(c);const body=chunks.length?JSON.parse(Buffer.concat(chunks)):{};
 let value={},status=200;const path=req.url;
 if(path==='/api/test/mode'){mode=body.mode;timeIds=new Set();lastTimeId='';timeAttempts=ackCount=terminalResults=resultAttempts=eventPosts=0;}
 else if(path==='/api/test/state')value={uniqueTimeRequests:timeIds.size,lastTimeId,ackCount,terminalResults,eventPosts};
 else if(path==='/api/device/policy'){if(mode==='revoke')status=401;else value={...policy,sharingEnabled:mode==='permissions',serverTime:Date.now()};}
 else if(path==='/api/device/time-requests'&&req.method==='POST'){
  timeAttempts++;timeIds.add(body.clientRequestId);lastTimeId=body.clientRequestId;
  if(mode==='lostPost'&&timeAttempts===1){status=503;value={message:'Response intentionally unavailable after commit'};}else value={id:body.clientRequestId,...body,status:'pending'};
 }
 else if(path==='/api/device/time-requests'){if(mode==='historyFailure'){status=503;value={message:'History intentionally unavailable'};}else value=[];}
 else if(path==='/api/device/removal-requests')value=[];
 else if(path==='/api/device/commands')value=['expiredAck','journalLoss'].includes(mode)&&terminalResults===0?[{id:'command-1',data:{type:mode==='expiredAck'?'ALLOW_REMOVAL':'REFRESH_LOCATION',status:'queued',expiresAt:Date.now()+600000}}]:[];
 else if(path==='/api/device/commands/command-1/results'){
  if(body.status==='acknowledged'){ackCount++;value={status:mode==='expiredAck'?'expired':'acknowledged',serverTime:Date.now()};}
  else{resultAttempts++;if(mode==='journalLoss'&&resultAttempts===1)status=503;else{terminalResults++;value={status:body.status,serverTime:Date.now()};}}
 }
 else if(path==='/api/device/events'){eventPosts++;value={accepted:body.events.map(e=>e.eventId),inserted:body.events.length};}
 else if(path!=='/api/device/heartbeat'){status=404;value={message:'Unknown isolated test endpoint'};}
 res.writeHead(status,{'content-type':'application/json'});res.end(JSON.stringify(value));
 }catch(e){res.writeHead(500);res.end(JSON.stringify({message:e.message}));}
});
await new Promise(r=>server.listen(5199,'0.0.0.0',r));
try{
 const child=spawn(adb,['-s',serial,'shell','am','instrument','-w','-r','-e','stub',process.env.CHILD_NATIVE_STUB||'http://10.0.2.2:5199',...(suite?['-e','suite',suite]:[]),'vn.familycare.child.test/vn.familycare.child.ChildInstrumentation'],{windowsHide:true});
 let gpsBusy=false;const gps=suite==='permissions'?setInterval(()=>{if(gpsBusy)return;gpsBusy=true;const fix=spawn(adb,['-s',serial,'emu','geo','fix','106.7009','10.7769'],{windowsHide:true,stdio:'ignore'});fix.once('exit',()=>gpsBusy=false);fix.once('error',()=>gpsBusy=false);},1000):null;
 let output='';for await(const c of child.stdout)output+=c;for await(const c of child.stderr)output+=c;
 await new Promise(resolve=>child.exitCode!==null?resolve():child.once('exit',resolve));
 if(gps)clearInterval(gps);
 await mkdir('outputs',{recursive:true});await writeFile(suite==='permissions'?'outputs/child-permission-tests.log':'outputs/child-native-tests.log',output);
 console.log(output.trim());if(!output.includes('assertions passed')||!output.includes('INSTRUMENTATION_CODE: -1'))process.exitCode=1;
}finally{server.closeAllConnections();await new Promise(r=>server.close(r));}
