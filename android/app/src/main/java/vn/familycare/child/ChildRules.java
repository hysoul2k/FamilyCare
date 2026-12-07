package vn.familycare.child;

import java.net.URI;
import java.time.*;
import java.util.Locale;

/** Platform independent validation shared by native screens and background work. */
public final class ChildRules {
 private ChildRules() {}
 public static String serverUrl(String input,boolean debug){
  try{
   URI u=new URI(input.trim());String host=u.getHost();
   if(host==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null||u.getPort()>65535||u.getPort()==0)throw new IllegalArgumentException();
   host=host.toLowerCase(Locale.ROOT);
   if(host.endsWith("."))host=host.substring(0,host.length()-1);
   if(host.equals("supabase.co")||host.endsWith(".supabase.co"))throw new IllegalArgumentException();
   if(!"https".equals(u.getScheme())&&!(debug&&"http".equals(u.getScheme())&&local(host)))throw new IllegalArgumentException();
   if(u.getRawPath()!=null&&!u.getRawPath().isEmpty()&&!u.getRawPath().equals("/"))throw new IllegalArgumentException();
   return new URI(u.getScheme(),null,host,u.getPort(),null,null,null).toString();
  }catch(Exception e){throw new IllegalArgumentException("Nhập địa chỉ HTTPS gốc của Family Care. Bản debug cho phép HTTP trong mạng nội bộ.",e);}
 }
 private static boolean local(String host){
  if(host.equals("localhost")||host.equals("[::1]")||host.equals("::1"))return true;
  String[] parts=host.split("\\.");if(parts.length!=4)return false;int[] ip=new int[4];
  try{for(int i=0;i<4;i++){if(!parts[i].matches("[0-9]{1,3}"))return false;ip[i]=Integer.parseInt(parts[i]);if(ip[i]>255)return false;}}catch(NumberFormatException e){return false;}
  return ip[0]==10||ip[0]==127||(ip[0]==192&&ip[1]==168)||(ip[0]==172&&ip[1]>=16&&ip[1]<=31);
 }
 public static boolean validTimeRequest(int minutes,String reason){return (minutes==5||minutes==15||minutes==30)&&reason!=null&&!reason.trim().isEmpty()&&reason.trim().length()<=500;}
 public static long nextUsageBoundary(long start,String timezone){
  ZoneId zone;try{zone=ZoneId.of(timezone);}catch(Exception e){zone=ZoneId.of("Asia/Ho_Chi_Minh");}
  return Instant.ofEpochMilli(start).atZone(zone).withMinute(0).withSecond(0).withNano(0).plusHours(1).toInstant().toEpochMilli();
 }
 public static long retrySeconds(int failures){return Math.min(900,30L<<Math.min(5,Math.max(0,failures)));}
 public static boolean canRelease(String type,String status,long expiresAt,long now,boolean supported){return supported&&"ALLOW_REMOVAL".equals(type)&&"acknowledged".equals(status)&&expiresAt>now;}
 public static boolean freshLocation(long captured,long now,double accuracy){return captured<=now&&now-captured<=120000&&Double.isFinite(accuracy)&&accuracy>=0;}
 public static boolean mayUpload(String kind,boolean usage,boolean calls,boolean fine,boolean coarse,boolean requiresFine){
  switch(kind){case "usage":return usage;case "call":return calls;case "location":return requiresFine?fine:(fine||coarse);default:return false;}
 }
 public static boolean verifiedAcknowledgement(String status,long expiresAt,long serverNow){return "acknowledged".equals(status)&&expiresAt>serverNow;}
 public static java.util.Set<String> controlReportPackages(java.util.Set<String> explicit,java.util.Set<String> previous,java.util.Set<String> installed,boolean sharing){
  java.util.Set<String> result=new java.util.HashSet<>(explicit);result.addAll(previous);if(sharing)result.addAll(installed);return result;
 }
}
