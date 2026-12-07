import {test} from 'node:test';
import assert from 'node:assert/strict';

test('navigation and controls use selected child permissions rather than family union',async()=>{
 const {canForChild,visibleSections}=await import('../lib/manager.mjs');
 const data={role:'parent',permissions:['calls.read','device.enroll'],childPermissions:{a:['calls.read','device.enroll'],b:['usage.read']}};
 assert.equal(canForChild(data,'b','device.enroll'),false);
 assert.equal(canForChild(data,'a','device.enroll'),true);
 assert.equal(canForChild(data,'missing','calls.read'),false);
 assert.equal(visibleSections(data,'b').includes('calls'),false);
 assert.equal(visibleSections(data,'a').includes('calls'),true);
 assert.equal(visibleSections(data,'b').includes('time'),true);
 assert.equal(visibleSections(data,'b').includes('caregivers'),false);
 assert.equal(canForChild({role:'owner'},'a','device.enroll'),true);
});
test('teacher and babysitter defaults do not include parental device controls',async()=>{
 const {roleDefaults,rolePermissions}=await import('../lib/manager.mjs');
 for(const role of ['teacher','babysitter','caregiver']){
  assert.equal(rolePermissions(role).includes('command.lock'),false);
  assert.equal(roleDefaults(role).includes('policy.write'),false);
 }
 assert.equal(roleDefaults('teacher').includes('location.read'),false);
 assert.equal(roleDefaults('babysitter').includes('location.read'),true);
});

test('request inbox spans allowed children while respecting each child permission and expiry',async()=>{
 const {managerRequests,pendingRequests,newIncomingRequests}=await import('../lib/manager.mjs');
 const now=1000,data={family:{id:'f'},role:'parent',childPermissions:{a:['alerts.read'],b:['policy.approve']},records:[
  {id:'one',kind:'time_request',data:{childId:'a',status:'pending',expiresAt:5000}},
  {id:'two',kind:'time_request',data:{childId:'b',status:'pending',expiresAt:5000}},
  {id:'old',kind:'time_request',data:{childId:'b',status:'pending',expiresAt:500}},
  {id:'sos',kind:'alert',data:{childId:'a',type:'sos',status:'open'}},
  {id:'remove',kind:'removal_request',data:{childId:'a',status:'pending',expiresAt:5000}},
 ]};
 assert.deepEqual(managerRequests(data).map(r=>r.id),['two','old','sos']);
 assert.deepEqual(pendingRequests(data,now).map(r=>r.id),['two','sos']);
 assert.deepEqual(newIncomingRequests(null,data,now),[]);
 assert.deepEqual(newIncomingRequests({...data,records:[]},data,now).map(r=>r.id),['two','sos']);
 assert.deepEqual(newIncomingRequests({...data,family:{id:'other'}},data,now),[]);
 assert.ok(managerRequests({...data,role:'owner'}).some(r=>r.id==='remove'));
});

test('app controls distinguish desired policy from OS confirmation and unsupported platforms',async()=>{
 const {applicationControl,filterManagedApps}=await import('../lib/manager.mjs');
 const device={data:{platform:'Android',capabilities:{app_block:'supported'},appliedPolicyVersion:1,policy:{version:2,essentialPackages:[],blockedPackages:['com.google.android.youtube'],appLimits:{}},appStates:[{packageId:'com.google.android.youtube',state:'allowed'}],appStatePolicyVersion:1}};
 const pending=applicationControl(device,'com.google.android.youtube',true);assert.equal(pending.canBlock,true);assert.equal(pending.state,'pending');
 const applied=applicationControl({data:{...device.data,appStateAt:Date.now(),appStatePolicyVersion:2,appStates:[{packageId:'com.google.android.youtube',state:'blocked'}]}},'com.google.android.youtube',true);
 assert.equal(applied.state,'blocked');assert.match(applied.label,/xác nhận/);
 assert.equal(applicationControl({data:{...device.data,protectedPackages:['com.google.android.youtube']}},'com.google.android.youtube',true).canBlock,false);
 assert.equal(applicationControl(device,'com.google.android.youtube',false).canBlock,false);
 const ios=applicationControl({data:{platform:'Web/iOS',capabilities:{app_block:'unsupported'},policy:device.data.policy}},'com.zing.zalo',true);
 assert.equal(ios.canBlock,false);assert.match(ios.reason,/iOS|iPhone|web/i);
 assert.equal(applicationControl({data:{...device.data,status:'revoked'}},'com.zing.zalo',true).canBlock,false);
 assert.equal(applicationControl({data:{...device.data,platform:'iOS',managementMode:'none'}},'com.zing.zalo',true).canBlock,false);
 assert.equal(applicationControl({data:{...device.data,status:'revoked',appStateAt:Date.now(),appStatePolicyVersion:2,appStates:[{packageId:'com.google.android.youtube',state:'blocked'}]}},'com.google.android.youtube',true).state,'revoked');
 assert.deepEqual(filterManagedApps([{name:'YouTube',packageId:'com.google.android.youtube'},{name:'Zalo',packageId:'com.zing.zalo'}],'zing.zalo').map(a=>a.name),['Zalo']);
});
test('approved time history remains approved after its original decision deadline',async()=>{
 const {managerRequestStatus}=await import('../lib/manager.mjs');
 assert.equal(managerRequestStatus({kind:'time_request',data:{status:'approved',expiresAt:500}},1000),'approved');
 assert.equal(managerRequestStatus({kind:'time_request',data:{status:'pending',expiresAt:500}},1000),'expired');
 assert.equal(managerRequestStatus({kind:'removal_request',data:{status:'approved',expiresAt:500}},1000),'expired');
});
test('policy-read-only app reports do not reveal installed apps outside explicitly shared policy targets',async()=>{
 const {projectRecords}=await import('../lib/server/access.mjs');
 const record={id:'d',kind:'device',data:{childId:'c',policy:{blockedPackages:['com.learn'],essentialPackages:[],appLimits:{},schedules:[]},appStates:[{packageId:'com.learn',state:'blocked'},{packageId:'com.private.app',state:'allowed'}],protectedPackages:['com.private.app']}};
 const actor={role:'parent',grants:[{data:{childId:'c',permissions:['policy.read']}}]};
 const result=projectRecords([record],actor)[0].data;
 assert.deepEqual(result.appStates.map(a=>a.packageId),['com.learn']);assert.deepEqual(result.protectedPackages,[]);
});
test('existing essential and schedule rules stay editable when app inventory is unavailable',async()=>{
 const {managedApps}=await import('../lib/manager.mjs');
 const apps=managedApps({data:{policy:{essentialPackages:['com.essential'],blockedPackages:[],appLimits:{},schedules:[{allowedPackages:['com.study']}]}}},[],'');
 assert.deepEqual(apps.map(a=>a.packageId).sort(),['com.essential','com.study']);
});
