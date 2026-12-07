/** SSE invalidation with bounded fallback; only one snapshot request is active at a time. */
export function startManagerLive({url,refresh,onState=(_state)=>{},onAccess=(_status)=>{},EventSourceImpl=globalThis.EventSource,fetcher=globalThis.fetch,documentTarget=globalThis.document,windowTarget=globalThis.window,pollMs=3000,reconnectMs=5000,reconcileMs=30000}){
 let disposed=false,denied=false,source=null,pollTimer,reconnectTimer,reconcileTimer,recoveryTimer,requestController,revision=null,running=false,again=false,mode='connecting',transport='connecting';
 const visible=()=>documentTarget?.visibilityState!=='hidden';
 const state=next=>{if(disposed)return;mode=next;onState({mode:next,checkedAt:Date.now()});};
 const close=()=>{source?.close();source=null;};
 const clear=()=>{clearTimeout(pollTimer);clearTimeout(reconnectTimer);clearTimeout(reconcileTimer);clearTimeout(recoveryTimer);requestController?.abort();requestController=null;close();};
 async function snapshot(){
  if(disposed||!visible())return;
  if(running){again=true;return;}
  running=true;
  try{
   do{again=false;try{const result=await refresh();if(!disposed&&!denied){if(result===false)state('offline');else if(result!==null&&mode==='offline'&&transport!=='connecting')state(transport);}}catch{if(!disposed&&!denied)state('offline');}}while(again&&!disposed&&visible());
  }finally{running=false;}
 }
 function recoverAccess(){if(disposed||!denied||!visible())return;void snapshot();recoveryTimer=setTimeout(recoverAccess,pollMs);}
 function access(status=403){if(disposed||denied)return;denied=true;clear();state('access');onAccess(status);void snapshot();recoveryTimer=setTimeout(recoverAccess,pollMs);}
 const changed=value=>{if(typeof value?.revision!=='string')throw Error('Invalid revision');if(revision!==value.revision){revision=value.revision;void snapshot();}};
 async function poll(){
  if(disposed||denied||!visible())return;
  requestController=new AbortController();
  const current=requestController;
  try{
   const check=new URL(url,globalThis.location?.origin||'http://localhost');check.pathname='/api/revision';
   const response=await fetcher(check.pathname+check.search,{credentials:'same-origin',cache:'no-store',signal:current.signal});
   if(disposed||current.signal.aborted)return;
   if(response.status===401||response.status===403){access(response.status);return;}
   if(!response.ok)throw Error('Revision unavailable');changed(await response.json());if(!source){transport='polling';state('polling');}
  }catch{if(!disposed&&!current.signal.aborted)state('offline');}
  finally{if(requestController===current)requestController=null;if(!disposed&&!denied&&visible()&&!source)pollTimer=setTimeout(poll,pollMs);}
 }
 function fallback(){
  if(disposed||denied||!visible())return;
  close();transport='polling';state('polling');clearTimeout(pollTimer);void poll();
  clearTimeout(reconnectTimer);if(EventSourceImpl)reconnectTimer=setTimeout(connect,reconnectMs);
 }
 function connect(){
  if(disposed||denied||!visible())return;
  close();clearTimeout(pollTimer);
  if(!EventSourceImpl){fallback();return;}
  transport='connecting';state('connecting');
  let current;
  try{current=new EventSourceImpl(url);source=current;}catch{fallback();return;}
  const valid=()=>!disposed&&!denied&&source===current;
  current.addEventListener('ready',event=>{if(!valid())return;try{transport='live';state('live');changed(JSON.parse(event.data));}catch{fallback();}});
  current.addEventListener('change',event=>{if(!valid())return;try{transport='live';state('live');changed(JSON.parse(event.data));}catch{fallback();}});
  current.addEventListener('access',event=>{if(valid()){let status=403;try{status=JSON.parse(event.data).status===401?401:403;}catch{}access(status);}});
  current.addEventListener('retry',()=>{if(valid())fallback();});
  current.onerror=()=>{if(valid())fallback();};
 }
 function reconcile(){if(disposed||denied||!visible())return;void snapshot();reconcileTimer=setTimeout(reconcile,reconcileMs);}
 function restart(){
  if(disposed)return;
  clear();
  if(!visible()){state('paused');return;}
  if(denied){state('access');void snapshot();recoveryTimer=setTimeout(recoverAccess,pollMs);return;}
  connect();void snapshot();reconcileTimer=setTimeout(reconcile,reconcileMs);
 }
 function offline(){clear();state('offline');}
 documentTarget?.addEventListener('visibilitychange',restart);windowTarget?.addEventListener('online',restart);windowTarget?.addEventListener('offline',offline);windowTarget?.addEventListener('focus',restart);
 connect();reconcileTimer=setTimeout(reconcile,reconcileMs);
 return ()=>{if(disposed)return;disposed=true;again=false;clear();documentTarget?.removeEventListener('visibilitychange',restart);windowTarget?.removeEventListener('online',restart);windowTarget?.removeEventListener('offline',offline);windowTarget?.removeEventListener('focus',restart);};
}
