package vn.familycare.parent;
import java.util.Map;
import java.util.Set;
public class ManagerAccessTest {
 public static void main(String[] args) {
  var grants=Map.of("child-a",Set.of("usage.read"),"child-b",Set.of("policy.write"));
  check(ManagerAccess.can("caregiver",grants,"child-a","usage.read"),"Granted child is readable");
  check(!ManagerAccess.can("caregiver",grants,"child-a","policy.write"),"Other child's grant must not authorize mutation");
  check(!ManagerAccess.can("caregiver",grants,"unknown","usage.read"),"Unknown child denied");
  check(!ManagerAccess.can("caregiver",Map.of(),"child-a","usage.read"),"Revoked snapshot denied");
  check(!ManagerAccess.can("parent",grants,"child-a","caregiver.manage"),"Parent role does not confer ownership");
  check(ManagerAccess.can("owner",Map.of(),"child-a","policy.write"),"Owner can manage own snapshot child");
  check(!ManagerAccess.can("owner",Map.of(),"","policy.write"),"No selected child denies child action");
  check("http://10.0.2.2:5173".equals(ManagerAccess.apiOrigin("http://10.0.2.2:5173/")),"Native Origin must match backend URL.origin exactly");
  check("https://example.org".equals(ManagerAccess.apiOrigin("https://example.org/")),"HTTPS origin omits the trailing slash");
  System.out.println("Manager access: 9 assertions passed");
 }
 static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
}
