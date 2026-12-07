import {z} from 'zod';
import {digest,readSession,checkPassword,hashPassword} from './auth.mjs';

export function validAvatar(value){
 if(value===null)return true;
 if(typeof value!=='string'||value.length>220000)return false;
 const match=/^data:image\/(png|jpeg);base64,([A-Za-z0-9+/]+={0,2})$/.exec(value);if(!match)return false;
 const bytes=Buffer.from(match[2],'base64');if(bytes.length>163840||bytes.length<24||bytes.toString('base64')!==match[2])return false;
 let width=0,height=0;
 if(match[1]==='png'){
  if(bytes.subarray(0,8).toString('hex')!=='89504e470d0a1a0a'||bytes.readUInt32BE(8)!==13||bytes.subarray(12,16).toString()!=='IHDR'||bytes.subarray(-12).toString('hex')!=='0000000049454e44ae426082')return false;
  width=bytes.readUInt32BE(16);height=bytes.readUInt32BE(20);
 }else{
  if(bytes[0]!==255||bytes[1]!==216||bytes[bytes.length-2]!==255||bytes[bytes.length-1]!==217)return false;
  let offset=2;
  while(offset+4<bytes.length){
   if(bytes[offset++]!==255)return false;
   while(bytes[offset]===255)offset++;
   const marker=bytes[offset++];if(marker===218||marker===217)break;
   const length=bytes.readUInt16BE(offset);if(length<2||offset+length>bytes.length)return false;
   if([192,193,194].includes(marker)){
    if(length<8)return false;height=bytes.readUInt16BE(offset+3);width=bytes.readUInt16BE(offset+5);break;
   }
   offset+=length;
  }
 }
 return width>0&&height>0&&width<=2048&&height<=2048;
}
export const avatarSchema=z.string().max(220000).nullable().refine(validAvatar,'Ảnh không hợp lệ. Hãy chọn ảnh JPG hoặc PNG.');
const displayName=z.string().trim().min(1).max(100);
export const childProfileSchema=z.object({name:displayName,age:z.number().int().min(0).max(17),avatar:avatarSchema.optional(),school:z.string().trim().max(150).optional(),className:z.string().trim().max(50).optional(),notes:z.string().trim().max(1000).optional()});
export async function accountProfile(store,userId){
 const row=await store.first('SELECT value FROM service_state WHERE key=?',['profile:'+userId]);
 return {phone:'',avatar:null,...(row?JSON.parse(row.value):{})};
}
export async function handleAccount({store,req,path,body,now,err,response}){
 const token=readSession(req),hash=token&&digest(token);
 const account=hash?await store.first('SELECT a.* FROM accounts a JOIN sessions s ON s.user_id=a.id WHERE s.token_hash=? AND s.expires_at>?',[hash,now]):null;
 if(!account)err('Hãy đăng nhập để cập nhật tài khoản.',401);
 if(path==='auth/profile'&&req.method==='GET')return response({userId:account.id,email:account.email,displayName:account.display_name,...await accountProfile(store,account.id)});
 if(path==='auth/profile'&&req.method==='PUT'){
  const value=z.object({displayName,phone:z.string().trim().max(32).regex(/^[+\d\s().-]*$/).optional(),avatar:avatarSchema.optional()}).strict().parse(body);
  const previous=await accountProfile(store,account.id),profile={...previous,...(value.phone!==undefined?{phone:value.phone}:{}),...(value.avatar!==undefined?{avatar:value.avatar}:{}),updatedAt:now};
  await store.batch([
   ['UPDATE accounts SET display_name=? WHERE id=?',[value.displayName,account.id]],
   ['INSERT INTO service_state(key,value) VALUES(?,?) ON CONFLICT(key) DO UPDATE SET value=excluded.value',['profile:'+account.id,JSON.stringify(profile)]]
  ]);
  return response({userId:account.id,email:account.email,displayName:value.displayName,...profile});
 }
 if(path==='auth/password'&&req.method==='PUT'){
  const value=z.object({currentPassword:z.string().min(1).max(256),newPassword:z.string().min(12).max(256)}).strict().parse(body),key='password:'+account.id;
  await store.run('INSERT INTO rate_limits(key,count,reset_at) VALUES(?,1,?) ON CONFLICT(key) DO UPDATE SET count=CASE WHEN reset_at<? THEN 1 ELSE count+1 END,reset_at=CASE WHEN reset_at<? THEN ? ELSE reset_at END',[key,now+60000,now,now,now+60000]);
  if((await store.first('SELECT count FROM rate_limits WHERE key=?',[key])).count>10)err('Thử quá nhiều lần. Hãy đợi một phút.',429);
  if(!await checkPassword(value.currentPassword,account.password_hash))err('Mật khẩu hiện tại không đúng.',401);
  if(value.currentPassword===value.newPassword)err('Mật khẩu mới cần khác mật khẩu hiện tại.');
  const encoded=await hashPassword(value.newPassword),results=await store.batch([
   ['UPDATE accounts SET password_hash=? WHERE id=? AND password_hash=?',[encoded,account.id,account.password_hash]],
   ['DELETE FROM sessions WHERE user_id=? AND token_hash<>? AND EXISTS(SELECT 1 FROM accounts WHERE id=? AND password_hash=?)',[account.id,hash,account.id,encoded]]
  ]);
  if(!results[0].meta.changes)err('Mật khẩu vừa được thay đổi. Hãy thử lại.',409);
  return response({ok:true,message:'Đã đổi mật khẩu và đăng xuất các phiên khác.'});
 }
 err('Không tìm thấy chức năng.',404);
}
