'use client';
import {useState} from 'react';
import {UserRound,ShieldCheck,Save,KeyRound,CheckCircle2,Eye,EyeOff} from 'lucide-react';
import {AvatarEditor} from './manager-avatar';

type User={userId:string;displayName:string;email:string;phone?:string;avatar?:string|null};
type Api=(path:string,method:string,body:unknown)=>Promise<any>;
export function ManagerAccountPanel({user,api,onSaved}:{user:User;api:Api;onSaved:()=>Promise<unknown>}){
 const [profile,setProfile]=useState({displayName:user.displayName,phone:user.phone||'',avatar:user.avatar||null as string|null});
 const [credentials,setCredentials]=useState({currentPassword:'',newPassword:'',confirmPassword:''});
 const [saving,setSaving]=useState(false),[changing,setChanging]=useState(false),[processing,setProcessing]=useState(false),[error,setError]=useState(''),[message,setMessage]=useState(''),[passwordError,setPasswordError]=useState(''),[passwordMessage,setPasswordMessage]=useState(''),[show,setShow]=useState(false);
 return <div className="account-grid">
  <section className="card account-card"><div className="panel-heading"><span className="panel-icon"><UserRound size={21}/></span><div><h2>Hồ sơ cá nhân</h2><p className="muted">Thông tin hiển thị trong không gian gia đình.</p></div></div>
   <form onSubmit={async e=>{e.preventDefault();setSaving(true);setError('');setMessage('');try{await api('auth/profile','PUT',profile);await onSaved();setMessage('Đã lưu hồ sơ cá nhân.');}catch(e){setError(e instanceof Error?e.message:'Không thể lưu hồ sơ.');}finally{setSaving(false);}}}>
    <AvatarEditor name={profile.displayName} value={profile.avatar} onChange={avatar=>setProfile(v=>({...v,avatar}))} onProcessingChange={setProcessing}/>
    <label className="field">Họ và tên<input required maxLength={100} autoComplete="name" value={profile.displayName} onChange={e=>setProfile({...profile,displayName:e.target.value})}/></label>
    <label className="field">Email đăng nhập<input readOnly type="email" value={user.email} autoComplete="email"/></label>
    <label className="field">Số điện thoại<input type="tel" maxLength={32} autoComplete="tel" placeholder="Chưa thêm số điện thoại" value={profile.phone} onChange={e=>setProfile({...profile,phone:e.target.value})}/></label>
    {error&&<p className="error-box" role="alert">{error}</p>}{message&&<p className="success-box" role="status"><CheckCircle2 size={17}/>{message}</p>}
    <div className="form-footer"><p className="muted">Ảnh và thông tin được đồng bộ theo tài khoản.</p><button className="button primary" disabled={saving||processing}><Save size={17}/>{saving?'Đang lưu…':'Lưu hồ sơ'}</button></div>
   </form>
  </section>
  <section className="card account-card"><div className="panel-heading"><span className="panel-icon blue"><ShieldCheck size={21}/></span><div><h2>Bảo mật tài khoản</h2><p className="muted">Bảo vệ quyền truy cập dữ liệu gia đình.</p></div></div>
   <div className="security-note"><KeyRound size={19}/><p>Đổi mật khẩu sẽ đăng xuất các phiên khác. Phiên hiện tại vẫn được giữ.</p></div>
   <form onSubmit={async e=>{e.preventDefault();setPasswordError('');setPasswordMessage('');if(credentials.newPassword!==credentials.confirmPassword){setPasswordError('Mật khẩu xác nhận chưa khớp.');return;}setChanging(true);try{await api('auth/password','PUT',{currentPassword:credentials.currentPassword,newPassword:credentials.newPassword});setCredentials({currentPassword:'',newPassword:'',confirmPassword:''});setPasswordMessage('Đã đổi mật khẩu và đăng xuất các phiên khác.');}catch(e){setPasswordError(e instanceof Error?e.message:'Không thể đổi mật khẩu.');}finally{setChanging(false);}}}>
    <label className="field">Mật khẩu hiện tại<input required type={show?'text':'password'} maxLength={256} autoComplete="current-password" value={credentials.currentPassword} onChange={e=>setCredentials({...credentials,currentPassword:e.target.value})}/></label>
    <label className="field">Mật khẩu mới<input aria-label="Mật khẩu mới" aria-describedby="password-length-hint" required minLength={12} maxLength={256} type={show?'text':'password'} autoComplete="new-password" value={credentials.newPassword} onChange={e=>setCredentials({...credentials,newPassword:e.target.value})}/><small id="password-length-hint">Tối thiểu 12 ký tự.</small></label>
    <label className="field">Xác nhận mật khẩu mới<input required minLength={12} maxLength={256} type={show?'text':'password'} autoComplete="new-password" value={credentials.confirmPassword} onChange={e=>setCredentials({...credentials,confirmPassword:e.target.value})}/></label>
    <button type="button" className="button text-button" onClick={()=>setShow(!show)}>{show?<EyeOff size={16}/>:<Eye size={16}/>} {show?'Ẩn mật khẩu':'Hiện mật khẩu'}</button>
    {passwordError&&<p className="error-box" role="alert">{passwordError}</p>}{passwordMessage&&<p className="success-box" role="status"><CheckCircle2 size={17}/>{passwordMessage}</p>}
    <div className="form-footer"><button className="button primary" disabled={changing}><KeyRound size={17}/>{changing?'Đang cập nhật…':'Đổi mật khẩu'}</button></div>
   </form>
  </section>
 </div>;
}
