'use client';
import {useEffect,useRef,useState} from 'react';
import {startManagerLive} from '@/lib/manager-live.mjs';

export function useManagerLive({enabled,familyId,userId,refresh,onAccess}:{enabled:boolean;familyId?:string;userId?:string;refresh:()=>Promise<unknown>;onAccess?:(status:number)=>void}){
 const callback=useRef(refresh),access=useRef(onAccess);callback.current=refresh;access.current=onAccess;
 const [state,setState]=useState({mode:'connecting',checkedAt:0});
 useEffect(()=>{
  if(!enabled)return;
  const url='/api/live'+(familyId?'?familyId='+encodeURIComponent(familyId):'');
  return startManagerLive({url,refresh:()=>callback.current(),onState:setState,onAccess:(status:number)=>access.current?.(status)});
 },[enabled,familyId,userId]);
 return state;
}
