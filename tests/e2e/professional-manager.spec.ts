import {test,expect} from '@playwright/test';

test('account and child profiles save real uploaded avatars, school details and password',async({page})=>{
 test.setTimeout(150000);page.setDefaultTimeout(15000);
 const id=Date.now()+'-'+Math.random().toString(36).slice(2),email=`profile-${id}@example.test`,familyName='Profile QA '+id;
 let password='Original profile password 123!',registered=false,family=false;
 const api=async(path:string,data?:unknown,method=data===undefined?'GET':'POST')=>{const r=await page.request.fetch('/api/'+path,{method,data});expect(r.ok(),`${path} HTTP ${r.status()}`).toBe(true);return r.json();};
 try{
  await api('auth/register',{name:'Profile QA',email,password});registered=true;
  await api('families',{name:familyName});family=true;const child=await api('children',{name:'Con QA',age:10});
  await page.goto('/');await page.getByRole('button',{name:'Cài đặt & dữ liệu',exact:true}).click();
  await expect(page.getByRole('heading',{name:'Hồ sơ cá nhân',exact:true})).toBeVisible();
  await page.getByLabel('Họ và tên',{exact:true}).fill('Nguyễn Minh Anh');await page.getByLabel('Số điện thoại',{exact:true}).fill('0901234567');
  const base64=await page.evaluate(()=>{const c=document.createElement('canvas');c.width=100;c.height=100;const x=c.getContext('2d')!;x.fillStyle='#168b82';x.fillRect(0,0,100,100);x.fillStyle='#fff';x.font='32px sans-serif';x.fillText('QA',22,62);return c.toDataURL('image/png').split(',')[1];});
  await page.getByLabel('Chọn ảnh đại diện',{exact:true}).setInputFiles({name:'avatar.png',mimeType:'image/png',buffer:Buffer.from(base64,'base64')});
  await expect(page.getByLabel('Phóng to',{exact:true})).toBeVisible();await page.getByRole('button',{name:'Lưu hồ sơ',exact:true}).click();
  await expect(page.getByText('Đã lưu hồ sơ cá nhân.',{exact:true})).toBeVisible();await page.reload();
  await page.getByRole('button',{name:'Cài đặt & dữ liệu',exact:true}).click();
  await expect(page.getByLabel('Họ và tên',{exact:true})).toHaveValue('Nguyễn Minh Anh');await expect(page.getByRole('img',{name:'Ảnh đại diện của Nguyễn Minh Anh'}).first()).toBeVisible();
  await page.evaluate(()=>window.scrollTo(0,0));await page.screenshot({path:'outputs/professional-manager-account-desktop.png',fullPage:true});
  await page.getByRole('button',{name:'Hồ sơ của trẻ',exact:true}).click();await page.getByRole('button',{name:'Chỉnh sửa hồ sơ',exact:true}).click();
  await page.getByRole('dialog').getByLabel('Chọn ảnh đại diện',{exact:true}).setInputFiles({name:'child.png',mimeType:'image/png',buffer:Buffer.from(base64,'base64')});
  await page.getByLabel('Trường học',{exact:true}).fill('Trường THCS Nguyễn Du');await page.getByLabel('Lớp học',{exact:true}).fill('6A');await page.getByLabel('Ghi chú chăm sóc',{exact:true}).fill('Liên hệ gia đình sau giờ học.');
  await page.getByRole('button',{name:'Lưu thay đổi',exact:true}).click();await expect(page.getByText('Trường THCS Nguyễn Du',{exact:true})).toBeVisible();
  const data=await api('bootstrap');const stored=data.records.find((r:any)=>r.id===child.id);expect(stored.data.avatar).toMatch(/^data:image\/jpeg;base64,/);expect(stored.data.className).toBe('6A');
  await page.getByRole('button',{name:'Cài đặt & dữ liệu',exact:true}).click();
  await page.getByLabel('Mật khẩu hiện tại',{exact:true}).fill('Wrong password 123!');await page.getByLabel('Mật khẩu mới',{exact:true}).fill('Updated profile password 456!');await page.getByLabel('Xác nhận mật khẩu mới',{exact:true}).fill('Updated profile password 456!');await page.getByRole('button',{name:'Đổi mật khẩu',exact:true}).click();
  await expect(page.getByText('Mật khẩu hiện tại không đúng.',{exact:true})).toBeVisible();await expect(page.getByRole('heading',{name:'Hồ sơ cá nhân',exact:true})).toBeVisible();
  await page.getByLabel('Mật khẩu hiện tại',{exact:true}).fill(password);await page.getByRole('button',{name:'Đổi mật khẩu',exact:true}).click();await expect(page.getByText('Đã đổi mật khẩu và đăng xuất các phiên khác.',{exact:true})).toBeVisible();password='Updated profile password 456!';
  await page.setViewportSize({width:390,height:844});await expect.poll(()=>page.locator('.sidebar').evaluate(e=>e.getBoundingClientRect().right)).toBeLessThanOrEqual(0);
  expect(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth)).toBe(true);
  await page.evaluate(()=>window.scrollTo(0,0));await page.screenshot({path:'outputs/professional-manager-account-mobile.png',fullPage:true});
 }finally{
  test.setTimeout(test.info().timeout+20000);
  if(registered){await page.request.post('/api/auth/login',{data:{email,password}});if(family)await page.request.post('/api/delete-data',{data:{confirm:familyName}});await page.request.post('/api/auth/delete-account',{data:{password}});}
 }
});

test('a delayed refresh cannot restore family data after logout',async({page})=>{
 let release:(()=>void)|undefined,delay=false;
 const bootstrap={user:{userId:'u',displayName:'Session QA',email:'session@example.test'},family:{id:'f',name:'Session family'},role:'owner',records:[],events:[]};
 await page.route('**/api/**',async route=>{
  const path=new URL(route.request().url()).pathname;
  if(path==='/api/bootstrap'){if(delay)await new Promise<void>(resolve=>{release=resolve;});return route.fulfill({json:bootstrap}).catch(()=>{});}
  return route.fulfill({json:{ok:true}});
 });
 await page.goto('/');await expect(page.getByText('Session family',{exact:true}).first()).toBeVisible();
 delay=true;await page.getByRole('button',{name:'Làm mới',exact:true}).click();await expect.poll(()=>!!release).toBe(true);
 await page.getByRole('button',{name:'Đăng xuất',exact:true}).click();await expect(page.getByRole('heading',{name:'Chào mừng đến Family Care',exact:true})).toBeVisible();
 release?.();await page.waitForTimeout(150);
 await expect(page.getByRole('heading',{name:'Chào mừng đến Family Care',exact:true})).toBeVisible();
 await expect(page.locator('.shell')).toHaveCount(0);
});

test('manager edits existing focus schedule and removes app quota without blocking the app',async({page})=>{
 let policy={version:1,dailyLimitMinutes:120,timezone:'Asia/Ho_Chi_Minh',essentialPackages:[],blockedPackages:[],appLimits:{'com.learn':60},schedules:[{name:'Học tối',start:'19:00',end:'20:00',days:[1,2,3,4,5],allowedPackages:[]}]};
 const changes:any[]=[];
 await page.route('**/api/**',async route=>{
  if(route.request().method()==='PUT'){
   const body=route.request().postDataJSON();changes.push(body);policy={...body.policy,version:policy.version+1};return route.fulfill({json:{policy}});
  }
  return route.fulfill({json:{user:{userId:'u',displayName:'Policy QA',email:'policy@example.test'},family:{id:'f',name:'Policy family'},role:'owner',events:[],records:[
   {id:'c',kind:'child',createdAt:1,data:{name:'Child',age:10}},
   {id:'d',kind:'device',createdAt:1,data:{name:'Phone',childId:'c',policy,capabilities:{app_block:'supported'},installedApps:[{packageId:'com.learn',name:'Learn'}]}}
  ]}});
 });
 await page.goto('/');await page.getByRole('button',{name:'Thời gian sử dụng',exact:true}).click();
 await page.getByRole('button',{name:'Chỉnh sửa lịch',exact:true}).click({timeout:5000});
 await page.getByLabel('Tên lịch',{exact:true}).fill('Học buổi tối');await page.getByRole('button',{name:'Lưu thay đổi',exact:true}).click();
 await expect(page.getByText('Học buổi tối',{exact:true})).toBeVisible();expect(changes[0].policy.schedules).toHaveLength(1);expect(changes[0].expectedVersion).toBe(1);
 await page.getByRole('button',{name:'Quản lý ứng dụng',exact:true}).click();await page.getByRole('button',{name:'Hạn mức',exact:true}).click();
 await page.getByRole('button',{name:'Bỏ hạn mức ứng dụng',exact:true}).click();await expect(page.getByRole('dialog')).toHaveCount(0);
 expect(changes[1].policy.appLimits['com.learn']).toBeUndefined();expect(changes[1].expectedVersion).toBe(2);
});

test('schedule editor refuses saving after a concurrent policy change shifts schedule indices',async({page})=>{
 page.setDefaultTimeout(7000);await page.clock.install();
 const a={name:'Lịch A',start:'18:00',end:'19:00',days:[1],allowedPackages:[]},b={name:'Lịch B',start:'19:00',end:'20:00',days:[1],allowedPackages:[]};
 let policy={version:1,dailyLimitMinutes:120,timezone:'Asia/Ho_Chi_Minh',essentialPackages:[],blockedPackages:[],appLimits:{},schedules:[a,b]},writes=0;
 await page.route('**/api/**',async route=>{
  if(route.request().method()==='PUT'){writes++;policy={...route.request().postDataJSON().policy,version:policy.version+1};return route.fulfill({json:{policy}});}
  return route.fulfill({json:{user:{userId:'u',displayName:'Concurrent QA',email:'concurrent@example.test'},family:{id:'f',name:'Family'},role:'owner',events:[],records:[{id:'c',kind:'child',createdAt:1,data:{name:'Child',age:10}},{id:'d',kind:'device',createdAt:1,data:{name:'Phone',childId:'c',policy}}]}});
 });
 await page.goto('/');await page.getByRole('button',{name:'Thời gian sử dụng',exact:true}).click();
 await page.locator('.list-row').filter({hasText:'Lịch A'}).getByRole('button',{name:'Chỉnh sửa lịch',exact:true}).click();
 policy={...policy,version:2,schedules:[b]};
 const refresh=page.waitForResponse(r=>new URL(r.url()).pathname==='/api/bootstrap');await page.clock.fastForward(31000);await refresh;
 await expect(page.locator('.list-row').filter({hasText:'Lịch A'})).toHaveCount(0);
 await page.getByRole('button',{name:'Lưu thay đổi',exact:true}).click();
 await expect(page.getByRole('dialog').getByRole('alert')).toContainText('Quy tắc đã thay đổi');expect(writes).toBe(0);expect(policy.schedules[0].name).toBe('Lịch B');
});
