import {test,expect} from '@playwright/test';

test('late denied-family response cannot replace a newer family selection',async({page})=>{
 let delay=false,release:()=>void=()=>{},waiting=false;
 const data=(family:string)=>({user:{userId:'u',displayName:'Race QA'},family:{id:family,name:'Family '+family},families:[{id:'a',name:'Family a'},{id:'b',name:'Family b'}],role:'owner',records:[],events:[]});
 await page.route('**/api/**',async route=>{
  const url=new URL(route.request().url());
  if(url.pathname==='/api/live')return route.fulfill({contentType:'text/event-stream',body:'event: ready\ndata: {"revision":"initial"}\n\n'});
  if(url.pathname==='/api/revision')return route.fulfill({json:{revision:'initial'}});
  const family=url.searchParams.get('familyId')||'a';
  if(delay&&family==='a'){delay=false;waiting=true;await new Promise<void>(resolve=>{release=resolve});return route.fulfill({status:403,json:{message:'old family denied'}}).catch(()=>{});}
  return route.fulfill({json:data(family)});
 });
 await page.goto('/');await expect(page.locator('.family-picker')).toContainText('Family a');await expect(page.getByRole('button',{name:'Làm mới',exact:true})).toBeEnabled();
 delay=true;await page.getByRole('button',{name:'Làm mới',exact:true}).click();await expect.poll(()=>waiting).toBe(true);
 await page.getByRole('combobox',{name:'Gia đình',exact:true}).selectOption('b');await expect(page.locator('.family-picker')).toContainText('Family b');
 release();await page.waitForTimeout(300);await expect(page.locator('.family-picker')).toContainText('Family b');
});

test('confirmed access revocation hides cached child data even if the next bootstrap fails',async({page})=>{
 let denied=false;
 await page.route('**/api/**',async route=>{
  const path=new URL(route.request().url()).pathname;
  if(path==='/api/live'){denied=true;return route.fulfill({contentType:'text/event-stream',body:'event: access\ndata: {"status":403}\n\n'});}
  if(denied)return route.abort('failed');
  return route.fulfill({json:{user:{userId:'u',displayName:'Revocation QA'},family:{id:'private',name:'Private revoked family'},role:'owner',records:[{id:'c',kind:'child',data:{name:'Private child label',age:10}}],events:[]}});
 });
 await page.goto('/');await expect(page.getByLabel('Trạng thái đồng bộ')).toContainText(/kiểm tra quyền|Mất kết nối|Đang kết nối/,{timeout:10000});
 await expect(page.getByText('Private child label',{exact:true})).toHaveCount(0);await expect(page.getByText('Private revoked family',{exact:true})).toHaveCount(0);
});

test('late child credential rejection cannot delete a newly paired credential',async({page})=>{
 let enrollment=0,delayOld=false,waiting=false,release:()=>void=()=>{};
 const policy={version:1,dailyLimitMinutes:120,timezone:'Asia/Ho_Chi_Minh',essentialPackages:[],blockedPackages:[],schedules:[]};
 page.on('dialog',dialog=>dialog.accept());
 await page.route('**/api/device/**',async route=>{
  const path=new URL(route.request().url()).pathname;
  if(path.endsWith('/enroll')){enrollment++;return route.fulfill({status:201,json:{deviceId:'d'+enrollment,token:String(enrollment).repeat(64),policy}});}
  if(path.endsWith('/policy')){
   if(delayOld&&route.request().headers().authorization==='Bearer '+'1'.repeat(64)){delayOld=false;waiting=true;await new Promise<void>(resolve=>{release=resolve});return route.fulfill({status:401,json:{message:'old token rejected'}}).catch(()=>{});}
   return route.fulfill({json:policy});
  }
  return route.fulfill({json:path.endsWith('/time-requests')?[]:{ok:true}});
 });
 await page.goto('/child');await page.getByLabel('Tên thiết bị',{exact:true}).fill('Old child');await page.getByLabel('Mã ghép',{exact:true}).fill('ABCD2345EFGH');await page.getByRole('button',{name:'Ghép với gia đình',exact:true}).click();
 await expect(page.getByRole('heading',{name:'Quy tắc gia đình'})).toBeVisible();delayOld=true;
 await page.getByRole('button',{name:'Làm mới',exact:true}).click();await expect.poll(()=>waiting).toBe(true);
 // An independent tab replaces the IndexedDB credential while the old tab still has a request in flight.
 await page.evaluate(async()=>{await new Promise<void>((resolve,reject)=>{const open=indexedDB.open('family-care-device',1);open.onerror=()=>reject(open.error);open.onsuccess=()=>{const db=open.result;const tx=db.transaction('credentials','readwrite');tx.objectStore('credentials').put({deviceId:'replacement',token:'2'.repeat(64)},'current');tx.oncomplete=()=>{db.close();resolve()};};});});
 release();await page.waitForTimeout(250);
 const stored=await page.evaluate(async()=>new Promise<any>(resolve=>{const open=indexedDB.open('family-care-device',1);open.onsuccess=()=>{const db=open.result;const get=db.transaction('credentials','readonly').objectStore('credentials').get('current');get.onsuccess=()=>{resolve(get.result);db.close()};};}));
 expect(stored?.token).toBe('2'.repeat(64));
});

test('child time request works without crypto.randomUUID on local HTTP',async({page})=>{
 await page.addInitScript(()=>Object.defineProperty(Crypto.prototype,'randomUUID',{value:undefined,configurable:true}));
 let id='';const policy={version:1,dailyLimitMinutes:120,timezone:'Asia/Ho_Chi_Minh',essentialPackages:[],blockedPackages:[],schedules:[]};
 await page.route('**/api/device/**',async route=>{
  const path=new URL(route.request().url()).pathname;
  if(path.endsWith('/enroll'))return route.fulfill({status:201,json:{deviceId:'child',token:'1'.repeat(64),policy}});
  if(path.endsWith('/policy'))return route.fulfill({json:policy});
  if(path.endsWith('/time-requests')&&route.request().method()==='POST'){id=route.request().postDataJSON().clientRequestId;return route.fulfill({status:201,json:{id:'request'}});}
  return route.fulfill({json:path.endsWith('/time-requests')?[]:{ok:true}});
 });
 await page.goto('/child');await page.getByLabel('Tên thiết bị',{exact:true}).fill('HTTP child');await page.getByLabel('Mã ghép',{exact:true}).fill('ABCD2345EFGH');await page.getByRole('button',{name:'Ghép với gia đình',exact:true}).click();
 await expect(page.getByRole('heading',{name:'Quy tắc gia đình'})).toBeVisible();await page.getByLabel('Lý do',{exact:true}).fill('Bài học');await page.getByRole('button',{name:'Gửi yêu cầu',exact:true}).click();
 await expect(page.getByRole('status')).toContainText('Đã gửi yêu cầu');expect(id).toMatch(/^[a-f0-9-]{36}$/);
});
