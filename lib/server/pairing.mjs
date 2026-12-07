import {randomBytes} from 'node:crypto';

// 32 unambiguous characters, 60 bits of entropy. Only the digest is persisted.
export function newPairingCode(){
 const alphabet='ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
 return [...randomBytes(12)].map(byte=>alphabet[byte&31]).join('');
}
export function normalizePairingCode(value){
 if(typeof value!=='string'||value.length>200)return null;
 const trimmed=value.trim();
 if(/^[a-f0-9]{64}$/.test(trimmed))return trimmed;
 const code=trimmed.replace(/[\s\u2010-\u2015-]/g,'').toUpperCase();
 return /^[A-HJ-NP-Z2-9]{12}$/.test(code)?code:null;
}
