'use client';
import {useState} from 'react';
import {Clock3,Bell,ShieldCheck} from 'lucide-react';
import {canForChild,managerRequests,pendingRequests,managerRequestStatus} from '@/lib/manager.mjs';

type Row={id:string;kind:string;createdAt:number;data:any};
type Props={data:any;busy:boolean;decideTime:(id:string,decision:string)=>void;decideRemoval:(id:string,decision:string)=>void;resolveSos:(id:string)=>void};
const labels:Record<string,string>={pending:'Chờ duyệt',approved:'Đã đồng ý',rejected:'Đã từ chối',expired:'Đã hết hạn',released:'Đã giải phóng quản lý',failed:'Thiết bị chưa thực hiện được',open:'Cần hỗ trợ',resolved:'Đã xử lý'};
const stamp=(n:number)=>new Date(n).toLocaleString('vi-VN');

export function ManagerRequestsPanel({data,busy,decideTime,decideRemoval,resolveSos}:Props){
 const [filter,setFilter]=useState('all');
 const requests:Row[]=managerRequests(data),pending:Row[]=pendingRequests(data);
 const records:Row[]=data.records||[],name=(id:string,kind:string,fallback:string)=>records.find(r=>r.id===id&&r.kind===kind)?.data.name||fallback;
 const shown=requests.filter(r=>filter==='all'||(filter==='pending'?pending.some(p=>p.id===r.id):r.kind===filter)).sort((a,b)=>b.createdAt-a.createdAt);
 return <section className="card requests-panel"><div className="section-head"><div><h2>Yêu cầu của con</h2><p className="muted">Tất cả trẻ được chia sẻ trong gia đình này. Yêu cầu mới tự xuất hiện khi đang mở bảng quản lý.</p></div><span className="badge sand">{pending.length} cần xử lý</span></div>
  <div className="requests-summary">{[['time_request','Xin thêm giờ',Clock3],['alert','SOS cần hỗ trợ',Bell],['removal_request','Xin gỡ ứng dụng',ShieldCheck]].map(([kind,label,Icon]:any)=><div key={kind}><Icon size={19}/><strong>{pending.filter(r=>r.kind===kind).length}</strong><span>{label}</span></div>)}</div>
  <label className="field request-filter">Lọc yêu cầu<select value={filter} onChange={e=>setFilter(e.target.value)}><option value="all">Tất cả</option><option value="pending">Đang chờ xử lý</option><option value="time_request">Xin thêm giờ</option><option value="alert">SOS</option><option value="removal_request">Xin gỡ ứng dụng</option></select></label>
  <div className="requests-list">{shown.map(r=>{
   const d=r.data,device=records.find(v=>v.kind==='device'&&v.id===d.deviceId);
   const status=managerRequestStatus(r);
   const canRelease=device?.data.status!=='revoked'&&device?.data.capabilities?.uninstall_protection==='supported'&&device?.data.uninstallProtection==='enabled';
   return <article className={'request-card '+(r.kind==='alert'&&status!=='resolved'?'request-urgent':'')} data-request-kind={r.kind} data-request-id={r.id} key={r.id}>
    <div className="section-head"><div><span className="eyebrow">{r.kind==='time_request'?'XIN THÊM GIỜ':r.kind==='alert'?'SOS TỪ CON':'XIN GỠ ỨNG DỤNG'}</span><h3>{name(d.childId,'child','Hồ sơ trẻ')} · {r.kind==='time_request'?`${d.minutes} phút`:r.kind==='alert'?'Con cần hỗ trợ':'Xin phép ba mẹ'}</h3></div><span className="badge sand">{r.kind==='removal_request'&&status==='approved'?'Đã duyệt · chờ điện thoại':labels[status]||status}</span></div>
    <p>{r.kind==='alert'?d.detail:d.reason}</p><p className="muted">{name(d.deviceId,'device','Thiết bị của con')} · {stamp(r.createdAt)}{d.expiresAt?` · Hết hạn ${stamp(d.expiresAt)}`:''}</p>
    {r.kind==='time_request'&&status==='pending'&&<div className="toolbar"><button className="button primary" disabled={busy||!canForChild(data,d.childId,'policy.approve')} onClick={()=>decideTime(r.id,'approved')}>Đồng ý</button><button className="button light" disabled={busy||!canForChild(data,d.childId,'policy.approve')} onClick={()=>decideTime(r.id,'rejected')}>Từ chối</button></div>}
    {r.kind==='alert'&&status!=='resolved'&&<div className="toolbar"><button className="button primary" disabled={busy||!canForChild(data,d.childId,'alerts.resolve')} onClick={()=>resolveSos(r.id)}>Đã xử lý</button>{!canForChild(data,d.childId,'alerts.resolve')&&<span className="muted">Bạn được xem SOS; quyền xử lý do ba mẹ cấp.</span>}</div>}
    {r.kind==='removal_request'&&status==='pending'&&data.role==='owner'&&<><div className="toolbar"><button className="button danger" disabled={busy||!canRelease} onClick={()=>{if(window.confirm('Cho phép điện thoại này giải phóng quản lý của Family Care? Cần thiết bị xác nhận thành công.'))decideRemoval(r.id,'approved');}}>Cho phép gỡ</button><button className="button light" disabled={busy} onClick={()=>decideRemoval(r.id,'rejected')}>Từ chối gỡ</button></div>{!canRelease&&<p className="muted">Thiết bị chưa xác nhận bật bảo vệ chống gỡ; chưa thể phát lệnh giải phóng quản lý.</p>}</>}
    {d.errorCode&&<p className="error-box">Thiết bị báo: {d.errorCode}</p>}
   </article>;
  })}</div>{!shown.length&&<div className="empty"><ShieldCheck size={30}/><p>Chưa có yêu cầu trong bộ lọc này. Con gửi từ app đã ghép với gia đình.</p></div>}
 </section>;
}
