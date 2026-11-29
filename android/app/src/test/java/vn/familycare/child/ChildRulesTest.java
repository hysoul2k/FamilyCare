package vn.familycare.child;

import java.time.*;

public final class ChildRulesTest {
 private static int assertions=0;
 private static void check(boolean value,String why){assertions++;if(!value)throw new AssertionError(why);}
 private static void invalid(String url,boolean debug){try{ChildRules.serverUrl(url,debug);throw new AssertionError("accepted: "+url);}catch(IllegalArgumentException expected){assertions++;}}
 public static void main(String[] args){
  check(ChildRules.serverUrl(" https://family.example/ ",false).equals("https://family.example"),"normalize root");
  check(ChildRules.serverUrl("http://10.0.2.2:5173",true).equals("http://10.0.2.2:5173"),"emulator host");
  invalid("http://family.example",true);invalid("http://192.168.1.2",false);
  invalid("https://user:secret@family.example",true);invalid("https://family.example/api",true);
  invalid("https://family.example/?token=x",true);invalid("https://x.supabase.co",true);
  invalid("https://family.example:99999",true);invalid("https://family.example/#x",true);
  check(ChildRules.validTimeRequest(5,"Con học bài"),"5 minutes accepted");
  check(ChildRules.validTimeRequest(15,"Con học bài")&&ChildRules.validTimeRequest(30,"Con học bài"),"15/30 accepted");
  check(!ChildRules.validTimeRequest(20,"Con học bài"),"arbitrary minutes rejected");
  check(!ChildRules.validTimeRequest(15,"  ")&&!ChildRules.validTimeRequest(15,"x".repeat(501)),"reason validation");
  long start=ZonedDateTime.of(2026,11,23,21,59,30,0,ZoneId.of("Asia/Ho_Chi_Minh")).toInstant().toEpochMilli();
  check(ChildRules.nextUsageBoundary(start,"Asia/Ho_Chi_Minh")-start==30000,"split at night/hour boundary");
  check(ChildRules.nextUsageBoundary(start+7200000,"Asia/Ho_Chi_Minh")-start==7230000,"midnight split");
  check(ChildRules.retrySeconds(0)==30&&ChildRules.retrySeconds(1)==60&&ChildRules.retrySeconds(20)==900,"bounded retry backoff");
  check(ChildRules.canRelease("ALLOW_REMOVAL","acknowledged",2000,1000,true),"approved current release");
  check(!ChildRules.canRelease("ALLOW_REMOVAL","queued",2000,1000,true),"no release before ACK");
  check(!ChildRules.canRelease("ALLOW_REMOVAL","acknowledged",1000,1000,true),"no expired release");
  check(!ChildRules.canRelease("LOCK_SCREEN","acknowledged",2000,1000,true),"no other command release");
  check(!ChildRules.canRelease("ALLOW_REMOVAL","acknowledged",2000,1000,false),"no unmanaged release");
  check(ChildRules.freshLocation(1000,2000,20)&&!ChildRules.freshLocation(1000,200000,20)&&!ChildRules.freshLocation(3000,2000,20)&&!ChildRules.freshLocation(1000,2000,Double.NaN),"fresh fix only");
  check(!ChildRules.mayUpload("call",true,false,true,true,false),"revoked call permission retains calls locally");
  check(!ChildRules.mayUpload("location",true,true,false,true,true),"coarse downgrade cannot upload precise backlog");
  check(ChildRules.mayUpload("location",false,false,false,true,false),"coarse backlog allowed with coarse permission");
  check(!ChildRules.mayUpload("usage",false,true,true,true,false),"revoked usage permission retains backlog");
  check(!ChildRules.verifiedAcknowledgement("expired",2000,1000)&&!ChildRules.verifiedAcknowledgement("",2000,1000),"HTTP success is not permission to execute");
  check(ChildRules.verifiedAcknowledgement("acknowledged",2000,1000)&&!ChildRules.verifiedAcknowledgement("acknowledged",1000,1000),"server clock and ACK both required");
  check(ChildRules.controlReportPackages(java.util.Set.of("explicit.app"),java.util.Set.of("old.rule.app"),java.util.Set.of("private.app"),false).equals(java.util.Set.of("explicit.app","old.rule.app")),"stopped sharing control reports include only parent-known policy targets");
  check(ChildRules.controlReportPackages(java.util.Set.of("explicit.app"),java.util.Set.of(),java.util.Set.of("installed.app"),true).contains("installed.app"),"explicit sharing permits installed-app state report");
  System.out.println("Child rules: "+assertions+" assertions passed");
 }
}
