'use client';
import {useEffect,useState} from 'react';

type Pairing={code:string;expiresAt:number;serverUrl:string;enrollUrl:string;pairingId:string};
type Device={id:string;createdAt:number;data:{name:string;status?:string;pairingId?:string}};
export function ManagerPairingPanel({pairing,devices,childName,onCopy}:{pairing:Pairing|null;devices:Device[];childName:string;onCopy:(value:string)=>void}){
 const [now,setNow]=useState(()=>Date.now());
 useEffect(()=>{const timer=setInterval(()=>setNow(Date.now()),1000);return()=>clearInterval(timer);},[]);
 const connected=pairing&&devices.find(d=>d.data.pairingId===pairing.pairingId&&d.data.status!=='revoked');
 const seconds=pairing?Math.max(0,Math.ceil((pairing.expiresAt-now)/1000)):0;
 return <div className="pairing-panel">
  <p>Kết nối app trẻ em với hồ sơ <strong>{childName}</strong>. Hai app cần dùng cùng địa chỉ máy chủ Family Care.</p>
  {!pairing?<ol><li>Nhấn “Tạo mã ghép” bên dưới.</li><li>Trên app trẻ em, nhập địa chỉ máy chủ và mã 12 ký tự.</li><li>Ghép thành công thì thiết bị xuất hiện trong danh sách của trẻ.</li></ol>:<>
   {connected?<div className="pairing-connected" role="status"><strong>Đã kết nối {connected.data.name}</strong><p>Mã đã dùng. Đóng cửa sổ để xem trạng thái thiết bị.</p></div>:<>
    <label className="field">Địa chỉ máy chủ<input readOnly value={pairing.serverUrl}/></label>
    <button type="button" className="button light" onClick={()=>onCopy(pairing.serverUrl)}>Sao chép địa chỉ</button>
    <div className="pairing-code-box"><span>MÃ KẾT NỐI CHO {childName.toUpperCase()}</span><code aria-label="Mã kết nối">{pairing.code.match(/.{1,4}/g)?.join(' – ')}</code><strong role="status">{seconds?`Còn ${Math.floor(seconds/60)}:${String(seconds%60).padStart(2,'0')} · Dùng một lần`:'Mã đã hết hạn · Hãy tạo mã mới'}</strong></div>
    <button type="button" className="button primary" disabled={!seconds} onClick={()=>onCopy(pairing.code)}>Sao chép mã</button>
    <p className="muted">{seconds?'Đang chờ app trẻ em ghép. Trạng thái tự làm mới mỗi 30 giây.':'Mã này không thể dùng để kết nối nữa.'}</p>
    <details className="integration-details"><summary>Thông tin gửi cho bạn phát triển app trẻ em</summary><p>Gửi POST đến <code>{pairing.enrollUrl}</code> với JSON:</p><pre>{JSON.stringify({code:pairing.code,name:'Điện thoại của con',platform:'Android'},null,2)}</pre><button type="button" className="button light" disabled={!seconds} onClick={()=>onCopy(JSON.stringify({serverUrl:pairing.serverUrl,enrollUrl:pairing.enrollUrl,code:pairing.code,expiresAt:pairing.expiresAt},null,2))}>Sao chép thông tin kết nối</button><a className="button light" href="/integration" target="_blank" rel="noreferrer">Xem hướng dẫn tích hợp API</a></details>
   </>}
  </>}
  <p className="info-box">Trên điện thoại, localhost là chính điện thoại đó. Dùng địa chỉ HTTPS của server hoặc IP LAN khi thử nghiệm. Chỉ chia sẻ mã cho thiết bị bạn muốn liên kết.</p>
 </div>;
}
