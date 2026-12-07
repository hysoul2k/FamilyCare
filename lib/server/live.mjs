import {digest,readSession} from './auth.mjs';
import {activeGrant} from './access.mjs';

const fail=(message,status)=>{throw Object.assign(Error(message),{status});};
export async function touchFamilyRevision(store,familyId){
 await store.run('INSERT INTO service_state(key,value) VALUES(?,?) ON CONFLICT(key) DO UPDATE SET value=excluded.value',['family-revision:'+familyId,crypto.randomUUID()]);
}

// Revalidate access every tick; never stream snapshots, tokens or child activity payloads.
export async function readManagerRevision(store,req){
 const now=Date.now(),token=readSession(req);
 const session=token?await store.first('SELECT a.id FROM sessions s JOIN accounts a ON a.id=s.user_id WHERE s.token_hash=? AND s.expires_at>?',[digest(token),now]):null;
 if(!session)fail('Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại.',401);
 const [owned,rawGrants]=await Promise.all([
  store.all('SELECT id FROM families WHERE owner_id=?',[session.id]),
  store.all("SELECT * FROM records WHERE kind='invitation' AND json_extract(data,'$.recipientUserId')=? AND json_extract(data,'$.status')='active'",[session.id]),
 ]);
 const grants=rawGrants.map(row=>store.row(row)).filter(row=>activeGrant(row,session.id,Date.now()));
 const ids=[...new Set([...owned.map(f=>f.id),...grants.map(g=>g.familyId)])];
 const familyId=new URL(req.url).searchParams.get('familyId')||ids[0]||null;
 if(familyId&&!ids.includes(familyId))fail('Quyền truy cập gia đình đã thay đổi hoặc đã hết ca chăm sóc.',403);
 const marker=familyId?await store.first('SELECT value FROM service_state WHERE key=?',['family-revision:'+familyId]):null;
 const scope=owned.some(f=>f.id===familyId)?'owner':grants.filter(g=>g.familyId===familyId).map(g=>({id:g.id,childId:g.data.childId,permissions:[...g.data.permissions].sort()})).sort((a,b)=>a.id.localeCompare(b.id));
 return {familyId,revision:digest(JSON.stringify([familyId,marker?.value||'initial',scope,ids.slice().sort()])),serverTime:Date.now()};
}

export async function liveResponse(req,{read,interval=2000}){
 const initial=await read();
 const encoder=new TextEncoder();let timer,stopped=false,controller,last=initial.revision;
 const stop=()=>{if(stopped)return;stopped=true;clearTimeout(timer);req.signal?.removeEventListener('abort',abort);};
 const send=(event,data)=>{if(!stopped)controller.enqueue(encoder.encode(`event: ${event}\ndata: ${JSON.stringify(data)}\n\n`));};
 const close=()=>{if(stopped)return;stop();controller.close();};
 const abort=()=>close();
 const tick=async()=>{
  try{
   const value=await read();if(stopped)return;
   if(value.revision!==last){last=value.revision;send('change',value);}else controller.enqueue(encoder.encode(': keep-alive\n\n'));
   timer=setTimeout(tick,interval);
  }catch(error){
   if(stopped)return;
   send(error.status===401||error.status===403?'access':'retry',{status:[401,403].includes(error.status)?error.status:503});close();
  }
 };
 const body=new ReadableStream({
  start(value){controller=value;send('ready',initial);if(req.signal?.aborted){close();return;}req.signal?.addEventListener('abort',abort,{once:true});timer=setTimeout(tick,interval);},
  cancel(){stop();},
 });
 return new Response(body,{headers:{'Content-Type':'text/event-stream; charset=utf-8','Cache-Control':'no-store, no-transform','X-Accel-Buffering':'no','X-Content-Type-Options':'nosniff'}});
}
