'use client';
import {Pencil,GraduationCap,StickyNote,Smartphone,UserRound,Link2} from 'lucide-react';
import {Avatar} from './manager-avatar';

export function ManagerChildProfile({child,deviceCount,canEdit,canPair,onEdit,onPair}:{child:{data:{name:string;age:number;avatar?:string|null;school?:string;className?:string;notes?:string}};deviceCount:number;canEdit:boolean;canPair:boolean;onEdit:()=>void;onPair:()=>void}){
 const info=child.data;
 return <section className="card child-profile-card"><div className="child-profile-header"><Avatar name={info.name} src={info.avatar} size="large"/><div><span className="eyebrow">HỒ SƠ CỦA TRẺ</span><h2>{info.name}</h2><p className="muted">{info.age} tuổi{info.className?` · Lớp ${info.className}`:''}</p></div>{canEdit&&<button className="button primary" onClick={onEdit}><Pencil size={16}/>Chỉnh sửa hồ sơ</button>}</div>
  <div className="profile-details-grid"><div><UserRound size={20}/><span><small>Họ tên / biệt danh</small><strong>{info.name}</strong></span></div><div><GraduationCap size={20}/><span><small>Trường học</small><strong>{info.school||'Chưa cập nhật'}</strong></span></div><div><GraduationCap size={20}/><span><small>Lớp học</small><strong>{info.className||'Chưa cập nhật'}</strong></span></div><div><Smartphone size={20}/><span><small>Thiết bị đang liên kết</small><strong>{deviceCount} thiết bị</strong></span></div></div>
  <div className="profile-notes"><h3><StickyNote size={18}/>Ghi chú chăm sóc</h3><p>{info.notes||'Thêm những thông tin hữu ích để cả gia đình cùng chăm sóc con.'}</p></div>
  {canPair&&<div className="form-footer"><p className="muted">Kết nối app trẻ em để bắt đầu nhận dữ liệu.</p><button className="button light" onClick={onPair}><Link2 size={16}/>Kết nối thiết bị</button></div>}
 </section>;
}
