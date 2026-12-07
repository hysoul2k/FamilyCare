// Standalone local backend for the two native APKs. Same service/API as web,
// real persistent SQLite; no web compiler or external database required.
import {createServer} from 'node:http';
import {DatabaseSync} from 'node:sqlite';
import {mkdirSync,existsSync,readFileSync,writeFileSync,readdirSync} from 'node:fs';
import {resolve,join} from 'node:path';
import {randomBytes} from 'node:crypto';
import {createApi} from '../lib/server/service.mjs';
import {maintenance} from '../lib/server/maintenance.mjs';

const state=resolve('.sites-runtime/android-local');mkdirSync(state,{recursive:true});
const testMode=process.argv.includes('--test');
const sqlite=new DatabaseSync(testMode?':memory:':join(state,'family-care.sqlite'));
sqlite.exec('PRAGMA foreign_keys=ON;PRAGMA busy_timeout=5000;CREATE TABLE IF NOT EXISTS fc_android_migrations(name TEXT PRIMARY KEY)');
for(const file of readdirSync(new URL('../drizzle/',import.meta.url)).filter(f=>f.endsWith('.sql')).sort()){
 if(sqlite.prepare('SELECT name FROM fc_android_migrations WHERE name=?').get(file))continue;
 sqlite.exec('BEGIN IMMEDIATE');try{sqlite.exec(readFileSync(new URL('../drizzle/'+file,import.meta.url),'utf8'));sqlite.prepare('INSERT INTO fc_android_migrations VALUES(?)').run(file);sqlite.exec('COMMIT');}catch(e){sqlite.exec('ROLLBACK');throw e;}
}
const keyPath=join(state,'data-key');if(!existsSync(keyPath))writeFileSync(keyPath,randomBytes(32).toString('hex'),{mode:0o600});
const wrap=(sql,params=[])=>({bind(...values){return wrap(sql,values);},async first(){return sqlite.prepare(sql).get(...params)||null;},async all(){return {results:sqlite.prepare(sql).all(...params)};},async run(){const result=sqlite.prepare(sql).run(...params);return {meta:{changes:result.changes},results:[]};}});
const db={provider:'SQLite/Android-local',prepare:wrap,async batch(statements){sqlite.exec('BEGIN IMMEDIATE');try{const results=[];for(const statement of statements)results.push(await statement.run());sqlite.exec('COMMIT');return results;}catch(e){sqlite.exec('ROLLBACK');throw e;}}};
const api=createApi(db,{dataKey:readFileSync(keyPath,'utf8')});
const port=Number(process.env.FC_ANDROID_PORT||5173);
const server=createServer(async(req,res)=>{
 try{
  if(!req.url?.startsWith('/api/')){res.writeHead(404,{'content-type':'application/json'});res.end(JSON.stringify({message:'Backend cho ứng dụng Android. Dùng hai APK để truy cập.'}));return;}
  const chunks=[];let size=0;for await(const chunk of req){size+=chunk.length;if(size>524288){res.writeHead(413);res.end();return;}chunks.push(chunk);}
  const headers=new Headers();for(const [name,value]of Object.entries(req.headers))if(value!==undefined)headers.set(name,Array.isArray(value)?value.join(', '):value);
  const response=await api(new Request(`http://${req.headers.host||'127.0.0.1:'+port}${req.url}`,{method:req.method,headers,body:chunks.length?Buffer.concat(chunks):undefined}));
  res.writeHead(response.status,{...Object.fromEntries(response.headers),...(testMode?{'X-FamilyCare-Local-Test':'true'}:{})});res.end(Buffer.from(await response.arrayBuffer()));
 }catch{res.writeHead(500,{'content-type':'application/json'});res.end(JSON.stringify({message:'Dịch vụ tạm thời không sẵn sàng.'}));}
});
let sweeping=false;const timer=setInterval(async()=>{if(sweeping)return;sweeping=true;try{await maintenance(db);}catch{console.warn('Local maintenance deferred.');}finally{sweeping=false;}},60000);timer.unref();
server.listen(port,'0.0.0.0',()=>console.log(`Android backend ready on port ${port} (${testMode?'disposable test database':'persistent local SQLite'}). No sample accounts or events.`));
for(const signal of ['SIGINT','SIGTERM'])process.on(signal,()=>{clearInterval(timer);server.close(()=>{sqlite.close();process.exit(0);});});
