export const roleLabels={owner:'Ba/mẹ · Chủ gia đình',parent:'Ba/mẹ cộng tác',teacher:'Giáo viên',babysitter:'Bảo mẫu',caregiver:'Người chăm sóc'};
export const permissionLabels={
 'child.read':'Xem hồ sơ trẻ','child.write':'Sửa hồ sơ trẻ','device.read':'Xem trạng thái thiết bị','device.enroll':'Tạo mã kết nối thiết bị','device.revoke':'Thu hồi kết nối',
 'policy.read':'Xem quy tắc','policy.write':'Sửa hạn mức và lịch tập trung','policy.approve':'Duyệt yêu cầu thêm giờ','command.lock':'Yêu cầu khóa màn hình',
 'location.read':'Xem vị trí và vùng an toàn','location.refresh':'Yêu cầu vị trí mới','usage.read':'Xem thời gian sử dụng','calls.read':'Xem nhật ký cuộc gọi',
 'zone.write':'Quản lý vùng an toàn','alerts.read':'Xem cảnh báo và SOS','alerts.resolve':'Đánh dấu cảnh báo đã xử lý',
 'insights.read':'Xem báo cáo phân tích','insights.create':'Tạo báo cáo phân tích','data.import':'Nhập và xác nhận dữ liệu'
};
const care=['child.read','device.read','location.read','usage.read','alerts.read','alerts.resolve'];
export function rolePermissions(role){return role==='parent'?Object.keys(permissionLabels):[...care];}
export function roleDefaults(role){return role==='teacher'?['child.read','device.read','usage.read','alerts.read']:role==='parent'?['child.read','device.read','policy.read','usage.read','alerts.read']:['child.read','device.read','location.read','alerts.read'];}
export function canForChild(data,childId,action){return data?.role==='owner'||!!data?.childPermissions?.[childId]?.includes(action);}
export function visibleSections(data,childId){
 const can=p=>canForChild(data,childId,p),sections=['overview'];
 if(data?.role==='owner'||Object.values(data?.childPermissions||{}).some(permissions=>permissions.includes('policy.approve')||permissions.includes('alerts.read')))sections.push('requests');
 if(can('child.read')||can('child.write'))sections.push('children');
 if(['device.read','device.enroll','device.revoke','command.lock','location.read','location.refresh','usage.read','calls.read','policy.read','policy.write','policy.approve'].some(can))sections.push('devices');
 if(['usage.read','policy.read','policy.write'].some(can))sections.push('apps');
 if(['usage.read','policy.read','policy.write','policy.approve'].some(can))sections.push('time');
 if(can('calls.read'))sections.push('calls');
 if(['location.read','location.refresh','zone.write'].some(can))sections.push('location');
 if(['insights.read','insights.create','data.import'].some(can))sections.push('insights');
 if(data?.role==='owner')sections.push('caregivers');
 if(can('alerts.read'))sections.push('alerts');
 sections.push('settings');return sections;
}
export function managerRequests(data){
 return (data?.records||[]).filter(r=>r.kind==='time_request'?canForChild(data,r.data.childId,'policy.approve'):r.kind==='removal_request'?data?.role==='owner':r.kind==='alert'&&r.data.type==='sos'&&canForChild(data,r.data.childId,'alerts.read'));
}
export function pendingRequests(data,now=Date.now()){
 return managerRequests(data).filter(r=>r.kind==='alert'?r.data.status!=='resolved':r.data.status==='pending'&&r.data.expiresAt>now);
}
export function managerRequestStatus(record,now=Date.now()){
 const d=record.data;return (d.status==='pending'||record.kind==='removal_request'&&d.status==='approved')&&d.expiresAt<=now?'expired':d.status;
}
export function newIncomingRequests(previous,next,now=Date.now()){
 if(!previous?.family?.id||previous.family.id!==next?.family?.id)return [];
 const seen=new Set(managerRequests(previous).map(r=>r.id));return pendingRequests(next,now).filter(r=>!seen.has(r.id));
}
export function filterManagedApps(apps,query){const key=query.trim().toLocaleLowerCase('vi');return apps.filter(a=>(a.name+' '+a.packageId).toLocaleLowerCase('vi').includes(key));}
export function managedApps(device,usage,query=''){
 const d=device?.data||{},p=d.policy||{},map=new Map();
 (d.installedApps||[]).forEach(a=>map.set(a.packageId,a));
 [...usage.map(e=>e.payload.packageId),...(p.blockedPackages||[]),...(p.essentialPackages||[]),...Object.keys(p.appLimits||{}),...(p.schedules||[]).flatMap(s=>s.allowedPackages||[])].forEach(id=>{if(!map.has(id))map.set(id,{packageId:id,name:id});});
 return filterManagedApps([...map.values()].map(a=>({...a,minutes:usage.filter(e=>e.payload.packageId===a.packageId).reduce((sum,e)=>sum+Number(e.payload.minutes||0),0)})),query);
}
export function applicationControl(device,packageId,canWrite,now=Date.now()){
 const d=device?.data||{},p=d.policy,platform=d.platform||'Chưa xác định',web=/web/i.test(platform),ios=/ios|iphone|ipad/i.test(platform),requestedBlocked=!!p?.blockedPackages?.includes(packageId);
 const protectedApp=!!p?.essentialPackages?.includes(packageId)||!!d.protectedPackages?.includes(packageId)||['vn.familycare.child','com.android.settings','com.android.systemui'].includes(packageId);
 const capable=d.capabilities?.app_block==='supported'&&!web&&(!ios||d.managementMode==='family_controls');
 let reason=!p?'Quy tắc của thiết bị chưa được chia sẻ.':d.status==='revoked'?'Kết nối thiết bị đã bị thu hồi.':!canWrite?'Bạn chưa được cấp quyền sửa quy tắc của trẻ này.':protectedApp?'Ứng dụng thiết yếu hoặc được Android bảo vệ; không chặn để giữ liên lạc và quyền truy cập hệ thống.':web?'Thiết bị đang dùng web/PWA: không thể khóa ứng dụng khác. iPhone cần app native Family Controls.':!capable?(ios?'iPhone cần app iOS native có Family Controls/Screen Time và phụ huynh cấp quyền.':'Cần thiết lập Device Owner hoặc Profile Owner trên Android; quyền xem thời gian sử dụng hoặc Device Admin chưa đủ để chặn từng app.') :'';
 let state='unknown',label='Chưa có xác nhận từ điện thoại';
 const actual=d.appStatePolicyVersion===p?.version&&d.appStateAt>now-120000?d.appStates?.find(a=>a.packageId===packageId):null;
 if(d.status==='revoked'){state='revoked';label='Đã thu hồi kết nối · trạng thái cũ không còn cập nhật';}
 else if(protectedApp){state='protected';label='Ứng dụng thiết yếu / được bảo vệ';}
 else if(!capable){state='unsupported';label='Thiết bị chưa có quyền chặn app';}
 else if(actual?.state==='blocked'){state='blocked';label='Đã chặn · điện thoại xác nhận';}
 else if(actual?.state==='allowed'){state=requestedBlocked?'pending':'allowed';label=requestedBlocked?'Chưa chặn · điện thoại báo vẫn cho phép':'Đang cho phép · điện thoại xác nhận';}
 else if(actual?.state==='not_installed'){state='not_installed';label='Điện thoại báo chưa cài ứng dụng';}
 else if(d.policyError){state='failed';label='Chưa thực thi được · xem trạng thái thiết bị';}
 else if(requestedBlocked||d.appliedPolicyVersion!==p?.version){state='pending';label=requestedBlocked?'Đã gửi quy tắc chặn · chờ điện thoại':'Chờ điện thoại cập nhật trạng thái';}
 else{state='policy_applied';label='Quy tắc đã áp dụng · chưa có trạng thái riêng app';}
 return {state,label,reason,canBlock:!reason,protectedApp,requestedBlocked,platform};
}
