package vn.familycare.parent;
import java.util.Map;
import java.util.Set;
public final class ManagerAccess {
 private ManagerAccess() {}
 public static String apiOrigin(String validatedRoot){return validatedRoot.replaceAll("/+$", "");}
 public static boolean can(String role,Map<String,Set<String>> grants,String childId,String action){
  if(childId==null||childId.isEmpty()||action==null)return false;
  return "owner".equals(role)||grants.getOrDefault(childId,Set.of()).contains(action);
 }
}
