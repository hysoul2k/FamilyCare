'use client';
import {AppWindow,ShieldCheck,Clock3} from 'lucide-react';
import {applicationControl} from '@/lib/manager.mjs';

type Props={device:any;apps:any[];search:string;setSearch:(value:string)=>void;busy:boolean;canWrite:boolean;hasUsage:(packageId:string)=>boolean;onQuota:(app:any)=>void;onEssential:(app:any)=>void;onBlock:(app:any)=>void};
const policyErrors:Record<string,string>={MANAGED_DEVICE_REQUIRED:'Điện thoại chưa được thiết lập quyền quản lý thiết bị.',USAGE_PERMISSION_REQUIRED:'App trẻ chưa được cấp quyền xem thời gian sử dụng.',UNSUSPEND_REJECTED:'Android chưa cho phép bỏ chặn một số ứng dụng.'};

export function ManagerAppsPanel({device,apps,search,setSearch,busy,canWrite,hasUsage,onQuota,onEssential,onBlock}:Props){
 const d=device?.data||{},p=d.policy,web=/web/i.test(d.platform||''),ios=/ios|iphone|ipad/i.test(d.platform||'');
 const modeLabels:Record<string,string>={device_owner:'Quản lý toàn bộ thiết bị Android',profile_owner:'Chỉ quản lý ứng dụng trong profile Android',family_controls:'Thiết bị báo Family Controls',none:'Máy cài thông thường'};
 const capable=d.capabilities?.app_block==='supported'&&!web&&(!ios||d.managementMode==='family_controls');
 const canEdit=!!p&&canWrite&&!busy&&d.status!=='revoked';
 return <section className="card manager-apps"><div className="section-head"><div><h2>Ứng dụng trên thiết bị</h2><p className="muted">{d.name||'Chưa chọn điện thoại'} · {d.platform||'Chưa xác định nền tảng'}</p></div><a className="button light" href="/guide#block-apps" target="_blank" rel="noreferrer">Cách khóa YouTube, Zalo</a></div>
  <div className={'app-control-banner '+(capable?'ready':'limited')}><ShieldCheck size={22}/><div><strong>{capable?'Thiết bị đã báo có khả năng chặn ứng dụng':web?'Web/PWA không thể khóa ứng dụng khác':ios?'Cần app iOS native và quyền Family Controls':'Cần quyền quản lý Android để chặn từng app'}</strong><p>{capable?(modeLabels[d.managementMode]||'Chỉ xem là đã chặn khi điện thoại gửi xác nhận.'):(web||ios?'iPhone cần app trẻ native được cấp quyền Screen Time/Family Controls. Bản web hiện tại chỉ hiển thị quy tắc và gửi yêu cầu.':'Cài APK và cấp Usage Access hoặc quyền khóa màn hình chưa đủ. Device Owner quản lý toàn máy; Profile Owner chỉ quản lý app trong profile đó.')}</p>{d.managementMode==='profile_owner'&&<p>YouTube/Zalo cài ngoài profile này sẽ không bị khóa bởi profile owner.</p>}</div></div>
  {d.status==='revoked'&&<p className="error-box">Kết nối đã bị thu hồi; không thể gửi quy tắc đến thiết bị này.</p>}
  {p&&<div className="app-policy-status"><span className="badge">Mong muốn v{p.version}</span><span className="badge sand">Đã áp dụng {d.appliedPolicyVersion?'v'+d.appliedPolicyVersion:'chưa xác nhận'}</span>{d.sharingActive===false&&<span className="badge sand">Đang dừng chia sẻ dữ liệu</span>}</div>}
  {d.policyError&&<p className="error-box">{policyErrors[d.policyError]||'Điện thoại báo chưa thực thi đầy đủ quy tắc. Xem trạng thái/lịch sử lệnh trong Thiết bị của con.'}</p>}
  {d.lastSeen&&Date.now()-d.lastSeen>120000&&<p className="info-box">Điện thoại chưa liên lạc gần đây. Quy tắc lưu mới sẽ chờ app trẻ kết nối; trạng thái cũ không xác nhận máy đang chặn lúc này.</p>}
  <label className="search"><input aria-label="Tìm ứng dụng" placeholder="Tìm YouTube, Zalo hoặc mã ứng dụng…" value={search} onChange={e=>setSearch(e.target.value)}/></label>
  <div className="apps-list">{apps.map(a=>{
   const control=applicationControl(device,a.packageId,canWrite),essential=!!p?.essentialPackages?.includes(a.packageId),osProtected=control.protectedApp&&!essential;
   return <article className="app-row expanded" key={a.packageId} data-package-id={a.packageId}>
    <span className="app-icon"><AppWindow size={22}/></span><div className="app-name"><strong>{a.name}</strong><small>{a.packageId}</small><small>{hasUsage(a.packageId)?`${Math.round(a.minutes*10)/10} phút đã nhận`:'Chưa có usage trong ngày'} · Hạn mức {p?(p.appLimits?.[a.packageId]??'không đặt'):'chưa được chia sẻ'}</small><span className={'badge '+(control.state==='blocked'?'green':'sand')}>{control.label}</span></div>
    <div className="app-row-actions"><button className="button light" disabled={!canEdit} onClick={()=>onQuota(a)}><Clock3 size={15}/>Hạn mức</button><button className="button light" disabled={!canEdit||osProtected} title={osProtected?'Android bảo vệ ứng dụng này; không thay đổi bằng quy tắc thiết yếu.':''} onClick={()=>onEssential(a)}>{essential?'Bỏ thiết yếu':'Đặt thiết yếu'}</button><button className={'button '+(control.requestedBlocked?'light':'danger')} title={control.reason||'Gửi quy tắc, chờ điện thoại thực thi và báo kết quả.'} disabled={busy||!control.canBlock} onClick={()=>onBlock(a)}>{control.requestedBlocked?'Bỏ chặn':'Chặn app'}</button></div>
   </article>;
  })}</div>
  {!apps.length&&<div className="empty"><AppWindow size={32}/><p>{search?'Không tìm thấy ứng dụng phù hợp. Thử tìm theo tên hoặc mã package.':'Chưa nhận được danh sách ứng dụng. Trên Android, ghép app trẻ, bật chia sẻ và chờ đồng bộ. Web/iPhone PWA không đọc được app khác.'}</p></div>}
  <p className="info-box">Chặn app khác với khóa màn hình. Quy tắc gửi từ đây cần app trẻ đang chạy và có quyền OS phù hợp. Ứng dụng gọi điện, cài đặt và app thiết yếu được giữ để con liên lạc.</p>
 </section>;
}
