import {test,expect} from '@playwright/test';

test('child requests and SOS appear in manager inbox and approval reaches child without manual refresh',async({page,browser})=>{
 test.setTimeout(180000);
 const suffix=Date.now()+'-'+Math.random().toString(36).slice(2),password='Live browser password 123!',familyName='Live browser '+suffix;
 let registered=false,family=false;
 const childContext=await browser.newContext({baseURL:'http://127.0.0.1:5173',viewport:{width:390,height:844}}),childPage=await childContext.newPage();
 const send=async(path:string,body:unknown)=>{const r=await page.request.post('/api/'+path,{data:body});expect(r.ok(),`${path}: ${r.status()}`).toBe(true);return r.json();};
 try{
  await send('auth/register',{name:'Live Parent',email:'live-'+suffix+'@example.test',password});registered=true;
  await send('families',{name:familyName});family=true;
  await send('children',{name:'Con thứ nhất',age:9});const child=await send('children',{name:'Con thứ hai',age:10});
  await page.goto('/');await expect(page.getByLabel('Trạng thái đồng bộ')).toContainText(/Trực tiếp|Tự cập nhật/,{timeout:45000});
  const pair=await send('pairing',{childId:child.id});await childPage.goto('/child');
  await childPage.getByLabel('Tên thiết bị',{exact:true}).fill('Web con live');await childPage.getByLabel('Mã ghép',{exact:true}).fill(pair.code);await childPage.getByRole('button',{name:'Ghép với gia đình',exact:true}).click();
  await expect(childPage.getByRole('heading',{name:'Quy tắc gia đình'})).toBeVisible();
  await childPage.getByLabel('Lý do',{exact:true}).fill('Hoàn thành bài học live');await childPage.getByRole('button',{name:'Gửi yêu cầu',exact:true}).click();
  await expect(page.getByRole('button',{name:/Yêu cầu của con/})).toContainText('1',{timeout:20000});
  await page.getByRole('button',{name:/Yêu cầu của con/}).click();
  const request=page.locator('[data-request-kind="time_request"]').filter({hasText:'Hoàn thành bài học live'});
  await expect(request).toContainText('Con thứ hai');await request.getByRole('button',{name:'Đồng ý',exact:true}).click();
  await expect(request).toContainText('Đã đồng ý');
  await expect(childPage.getByText(/Phút bổ sung cho ngày/)).toContainText('15',{timeout:20000});
  await childPage.getByLabel('Lời nhắn (không bắt buộc)').fill('Con cần ba mẹ xem SOS live');await childPage.getByRole('button',{name:'Gửi SOS cho gia đình'}).click();
  const sos=page.locator('[data-request-kind="alert"]').filter({hasText:'Con cần ba mẹ xem SOS live'});await expect(sos).toBeVisible({timeout:20000});
  await sos.getByRole('button',{name:'Đã xử lý',exact:true}).click();await expect(sos).toContainText('Đã xử lý');
  await page.screenshot({path:'outputs/manager-live-inbox.png',fullPage:true});
 }finally{
  test.setTimeout(test.info().timeout+30000);await childContext.close();
  if(registered){if(family)await page.request.post('/api/delete-data',{data:{confirm:familyName}});await page.request.post('/api/auth/delete-account',{data:{password}});}
 }
});

test('app panel distinguishes queued rule from mocked OS confirmation and disables iPhone web blocking',async({page})=>{
 let revision=1;
 const requests:any[]=[];
 const policy={version:1,dailyLimitMinutes:120,timezone:'Asia/Ho_Chi_Minh',essentialPackages:[],blockedPackages:[],appLimits:{},schedules:[]};
 const phone:any={id:'android',kind:'device',createdAt:1,data:{name:'Android QA',platform:'Android',managementMode:'device_owner',childId:'child',policy,appliedPolicyVersion:1,capabilities:{app_block:'supported'},appStatePolicyVersion:1,appStateAt:Date.now(),appStates:[{packageId:'com.google.android.youtube',state:'allowed'},{packageId:'com.zing.zalo',state:'allowed'}],installedApps:[{packageId:'com.google.android.youtube',name:'YouTube'},{packageId:'com.zing.zalo',name:'Zalo'}]}};
 await page.route('**/api/**',async route=>{
  const path=new URL(route.request().url()).pathname;
  if(path==='/api/live')return route.fulfill({contentType:'text/event-stream',body:`event: ready\ndata: ${JSON.stringify({revision:String(revision)})}\n\n`});
  if(path==='/api/revision')return route.fulfill({json:{revision:String(revision)}});
  if(route.request().method()==='PUT'){
   const value=route.request().postDataJSON();requests.push(value);phone.data.policy={...value.policy,version:phone.data.policy.version+1};revision++;
   return route.fulfill({json:{policy:phone.data.policy}});
  }
  return route.fulfill({json:{user:{userId:'parent',displayName:'App QA'},family:{id:'f',name:'App family'},role:'owner',events:[],records:[{id:'child',kind:'child',createdAt:1,data:{name:'Con QA',age:10}},phone,{id:'ios',kind:'device',createdAt:1,data:{name:'iPhone web QA',platform:'Web/iOS',childId:'child',policy,capabilities:{app_block:'unsupported'},installedApps:phone.data.installedApps}}]}});
 });
 await page.goto('/');await page.getByRole('button',{name:'Quản lý ứng dụng',exact:true}).click();
 await page.getByLabel('Tìm ứng dụng').fill('zing.zalo');await expect(page.locator('[data-package-id]')).toHaveCount(1);await expect(page.locator('[data-package-id]')).toContainText('Zalo');
 await page.getByLabel('Tìm ứng dụng').fill('');
 const youtube=page.locator('[data-package-id="com.google.android.youtube"]');
 await youtube.getByRole('button',{name:'Chặn app',exact:true}).click();await expect(youtube).toContainText('Đã gửi quy tắc chặn');
 expect(requests[0].policy.blockedPackages).toEqual(['com.google.android.youtube']);
 phone.data.appliedPolicyVersion=phone.data.policy.version;phone.data.appStatePolicyVersion=phone.data.policy.version;phone.data.appStateAt=Date.now();phone.data.appStates[0].state='blocked';revision++;
 await expect(youtube).toContainText('Đã chặn · điện thoại xác nhận',{timeout:20000});
 await youtube.getByRole('button',{name:'Bỏ chặn',exact:true}).click();expect(requests.at(-1).policy.blockedPackages).toEqual([]);
 await page.getByRole('combobox',{name:'Thiết bị',exact:true}).selectOption('ios');
 await expect(page.getByText('Web/PWA không thể khóa ứng dụng khác',{exact:true})).toBeVisible();await expect(youtube.getByRole('button',{name:'Chặn app',exact:true})).toBeDisabled();
 await page.screenshot({path:'outputs/manager-apps-platform.png',fullPage:true});
});
