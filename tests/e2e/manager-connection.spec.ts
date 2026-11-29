import {test,expect} from '@playwright/test';

test('manager creates code, external child enrolls, and teacher sees only shared controls',async({page,playwright})=>{
 test.setTimeout(180000);
 page.setDefaultTimeout(15000);
 const suffix=Date.now()+'-'+Math.random().toString(36).slice(2),password='Manager integration 123!',familyName='Manager QA '+suffix;
 const ownerMail=`manager-${suffix}@example.test`,teacherMail=`teacher-${suffix}@example.test`;
 const member=await playwright.request.newContext({baseURL:'http://127.0.0.1:5173'});
 let registered=false,memberRegistered=false,familyCreated=false;
 const send=async(client:any,path:string,body:any)=>{const r=await client.post('/api/'+path,{data:body});expect(r.ok(),`${path}: ${r.status()}`).toBe(true);return r.json();};
 const errors:string[]=[];page.on('pageerror',e=>errors.push(e.message));
 try{
  await send(page.request,'auth/register',{name:'Manager QA',email:ownerMail,password});registered=true;
  await send(page.request,'families',{name:familyName});familyCreated=true;
  const child=await send(page.request,'children',{name:'Con kết nối',age:10});
  await page.goto('/');await page.getByRole('button',{name:'Thiết bị của con',exact:true}).click();
  await page.getByRole('button',{name:'Tạo mã ghép',exact:true}).click();
  const dialog=page.getByRole('dialog');await dialog.getByRole('button',{name:'Tạo mã ghép',exact:true}).click();
  const code=await dialog.getByLabel('Mã kết nối',{exact:true}).innerText();expect(code.replace(/[^A-Z2-9]/g,'')).toHaveLength(12);
  await expect(dialog.getByRole('status')).toContainText('Dùng một lần');
  await expect(dialog.getByLabel('Địa chỉ máy chủ')).toHaveValue('http://127.0.0.1:5173');
  const external=await member.post('/api/device/enroll',{data:{code:code.replace(/ – /g,'-').toLowerCase(),name:'App con độc lập',platform:'Android'}});
  expect(external.status()).toBe(201);
  await expect(dialog.getByRole('status')).toContainText('Đã kết nối App con độc lập',{timeout:45000});
  await dialog.getByRole('button',{name:'Đóng',exact:true}).last().click();
  await expect(page.getByRole('heading',{name:'App con độc lập',exact:true})).toBeVisible();
  await send(member,'auth/register',{name:'Giáo viên QA',email:teacherMail,password});memberRegistered=true;
  await page.getByRole('button',{name:'Người chăm sóc',exact:true}).click();await page.getByRole('button',{name:'Tạo lời mời',exact:true}).click();
  await page.getByLabel('Họ tên',{exact:true}).fill('Giáo viên QA');await page.getByLabel('Email người nhận').fill(teacherMail);await page.getByRole('combobox',{name:'Vai trò',exact:true}).selectOption('teacher');
  await expect(page.getByLabel('Xem vị trí và vùng an toàn',{exact:true})).not.toBeChecked();
  await expect(page.getByLabel('Yêu cầu khóa màn hình',{exact:true})).toHaveCount(0);
  await page.getByLabel('Bắt đầu ca').fill('00:00');await page.getByLabel('Kết thúc ca').fill('00:00');
  await page.getByRole('button',{name:'Tạo liên kết lời mời'}).click();
  const inviteUrl=await dialog.locator('.pair-code code').innerText();
  await send(member,'invitations/accept',{token:new URL(inviteUrl).searchParams.get('invite')});
  await dialog.getByRole('button',{name:'Đóng',exact:true}).last().click();
  await page.getByRole('button',{name:'Làm mới',exact:true}).click();await page.getByRole('button',{name:'Phê duyệt',exact:true}).click();
  await page.getByRole('button',{name:'Tổng quan',exact:true}).click();await page.setViewportSize({width:390,height:844});
  await expect.poll(()=>page.locator('.sidebar').evaluate(e=>e.getBoundingClientRect().right)).toBeLessThanOrEqual(0);
  expect(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth)).toBe(true);
  await page.screenshot({path:'outputs/manager-mobile-connection.png',fullPage:true});
  await page.getByRole('button',{name:'Mở menu',exact:true}).click();
  await page.getByRole('button',{name:'Đăng xuất',exact:true}).click();
  await page.getByLabel('Email',{exact:true}).fill(teacherMail);await page.getByLabel('Mật khẩu',{exact:true}).fill(password);
  await page.locator('.auth-card form').getByRole('button',{name:'Đăng nhập',exact:true}).click();
  await expect(page.getByRole('heading',{name:'Không gian của Con kết nối',exact:true})).toBeVisible();
  await page.getByRole('button',{name:'Mở menu',exact:true}).click();
  const nav=page.locator('.sidebar nav');await expect(nav.getByRole('button',{name:'Thời gian sử dụng',exact:true})).toBeVisible();
  for(const label of ['Lịch sử cuộc gọi','Người chăm sóc','Vị trí & vùng an toàn'])await expect(nav.getByRole('button',{name:label,exact:true})).toHaveCount(0);
  const denied=await page.request.post('/api/pairing',{data:{childId:child.id}});expect(denied.status()).toBe(403);
  expect(errors).toEqual([]);
 }finally{
  test.setTimeout(test.info().timeout+20000);
  if(registered){await page.request.post('/api/auth/login',{data:{email:ownerMail,password}});if(familyCreated)await page.request.post('/api/delete-data',{data:{confirm:familyName}});await page.request.post('/api/auth/delete-account',{data:{password}});}
  if(memberRegistered)await member.post('/api/auth/delete-account',{data:{password}});
  await member.dispose();
 }
});

test('manager and integration guides work at phone width',async({page,request})=>{
 await page.setViewportSize({width:390,height:844});
 for(const [path,title] of [['/guide','Hướng dẫn app quản lý'],['/integration','Kết nối app trẻ em của nhóm bạn']]){
  await page.goto(path);await expect(page.getByRole('heading',{name:title,exact:true})).toBeVisible();
  expect(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth)).toBe(true);
 }
 const doc=await request.get('/integration/family-care-device-api.md');expect(doc.ok()).toBe(true);expect(await doc.text()).toContain('/api/device/enroll');
});

test('manager exposes lock action for capable device and sends selected device command',async({page})=>{
 let sent=false;
 await page.route('**/api/**',async route=>{
  const path=new URL(route.request().url()).pathname;
  if(path==='/api/devices/device-two/commands'){
   expect(route.request().postDataJSON()).toEqual({type:'LOCK_SCREEN'});sent=true;
   return route.fulfill({json:{id:'command-one',status:'queued'}});
  }
  await route.fulfill({json:{user:{displayName:'Parent QA',email:'qa@example.test'},family:{id:'family',name:'Family'},role:'owner',events:[],records:[
   {id:'child',kind:'child',createdAt:1,data:{name:'Con',age:10}},
   ...['device-one','device-two'].map(id=>({id,kind:'device',createdAt:1,data:{name:id,childId:'child',capabilities:{lock:'supported'},policy:{version:1,dailyLimitMinutes:120,timezone:'Asia/Ho_Chi_Minh',essentialPackages:[],blockedPackages:[],appLimits:{},schedules:[]}}}))
  ]}});
 });
 await page.goto('/');await page.getByRole('button',{name:'Thiết bị của con',exact:true}).click();
 await page.locator('.device-card').filter({has:page.getByRole('heading',{name:'device-two',exact:true})}).getByRole('button',{name:'Yêu cầu khóa màn hình',exact:true}).click({timeout:5000});
 await page.getByRole('dialog').getByRole('button',{name:'Gửi yêu cầu',exact:true}).click();
 await expect(page.getByRole('dialog')).toHaveCount(0);expect(sent).toBe(true);
});
