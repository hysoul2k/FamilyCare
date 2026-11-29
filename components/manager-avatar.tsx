'use client';
import {useEffect,useRef,useState} from 'react';
import {Camera,ImagePlus,Trash2} from 'lucide-react';

export function Avatar({name,src,size='normal',className=''}:{name:string;src?:string|null;size?:'small'|'normal'|'large';className?:string}){
 const [broken,setBroken]=useState(false);
 useEffect(()=>setBroken(false),[src]);
 const initials=(name||'?').trim().split(/\s+/).slice(-2).map(v=>v[0]).join('').toUpperCase();
 return <span className={`person-avatar person-avatar-${size} ${className}`}>{src&&!broken?<img src={src} alt={`Ảnh đại diện của ${name}`} onError={()=>setBroken(true)}/>:<span aria-hidden="true">{initials}</span>}</span>;
}

export function AvatarEditor({name,value,onChange,onProcessingChange}:{name:string;value?:string|null;onChange:(value:string|null)=>void;onProcessingChange?:(busy:boolean)=>void}){
 const input=useRef<HTMLInputElement>(null),picture=useRef<HTMLImageElement|null>(null),version=useRef(0);
 const [zoom,setZoom]=useState(1),[selected,setSelected]=useState(false),[busy,setBusy]=useState(false),[error,setError]=useState('');
 useEffect(()=>()=>{version.current++;},[]);
 function crop(image:HTMLImageElement,scale:number){
  const canvas=document.createElement('canvas');canvas.width=384;canvas.height=384;
  const context=canvas.getContext('2d');if(!context)throw Error('Không thể xử lý ảnh trên thiết bị này.');
  const side=Math.min(image.naturalWidth,image.naturalHeight)/scale;
  context.fillStyle='#fff';context.fillRect(0,0,384,384);context.drawImage(image,(image.naturalWidth-side)/2,(image.naturalHeight-side)/2,side,side,0,0,384,384);
  let result='';for(const quality of [.86,.7,.55,.4]){result=canvas.toDataURL('image/jpeg',quality);if(result.length<=218000)break;}
  if(result.length>218000)throw Error('Ảnh quá phức tạp. Hãy chọn ảnh khác.');
  onChange(result);
 }
 async function choose(file:File){
  setError('');const current=++version.current;
  if(!['image/jpeg','image/png','image/webp'].includes(file.type)){setError('Chọn ảnh JPG, PNG hoặc WebP.');return;}
  if(file.size>8*1024*1024){setError('Ảnh tối đa 8 MB.');return;}
  setBusy(true);onProcessingChange?.(true);const url=URL.createObjectURL(file);
  try{
   const image=new Image();image.src=url;await image.decode();
   if(current!==version.current)return;
   if(!image.naturalWidth||!image.naturalHeight||image.naturalWidth*image.naturalHeight>40000000)throw Error('Ảnh có độ phân giải quá lớn.');
   picture.current=image;crop(image,1);setZoom(1);setSelected(true);
  }catch(e){if(current===version.current)setError(e instanceof Error?e.message:'Không đọc được ảnh. Hãy chọn ảnh khác.');}
  finally{URL.revokeObjectURL(url);if(current===version.current){setBusy(false);onProcessingChange?.(false);}}
 }
 return <div className="avatar-editor">
  <div className="avatar-editor-preview"><Avatar name={name} src={value} size="large"/><span className="avatar-camera"><Camera size={16}/></span></div>
  <div className="avatar-editor-controls"><strong>Ảnh đại diện</strong><p className="muted">JPG, PNG hoặc WebP · Tối đa 8 MB</p>
   <input ref={input} type="file" accept="image/jpeg,image/png,image/webp" aria-label="Chọn ảnh đại diện" className="visually-hidden" onChange={e=>{const file=e.target.files?.[0];e.target.value='';if(file)void choose(file);}}/>
   <div className="toolbar"><button type="button" className="button light" disabled={busy} onClick={()=>input.current?.click()}><ImagePlus size={16}/>{busy?'Đang xử lý ảnh…':'Tải ảnh lên'}</button>{value&&<button type="button" className="button subtle-danger" disabled={busy} onClick={()=>{picture.current=null;setSelected(false);onChange(null);}}><Trash2 size={16}/>Xóa ảnh</button>}</div>
   {selected&&<label className="avatar-zoom">Phóng to<input type="range" min="1" max="3" step="0.05" value={zoom} onChange={e=>{const next=Number(e.target.value);setZoom(next);if(picture.current)crop(picture.current,next);}}/></label>}
   {error&&<p className="inline-error" role="alert">{error}</p>}
  </div>
 </div>;
}
