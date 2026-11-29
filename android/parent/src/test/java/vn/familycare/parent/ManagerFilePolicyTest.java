package vn.familycare.parent;
import java.util.Arrays;
public final class ManagerFilePolicyTest {
 public static void main(String[] args) {
  check(ManagerFilePolicy.mimeTypes(new String[]{"image/jpeg","image/png","image/webp"}),new String[]{"image/jpeg","image/png","image/webp"});
  check(ManagerFilePolicy.mimeTypes(new String[]{".JPG"}),new String[]{"image/jpeg","image/png","image/webp"});
  check(ManagerFilePolicy.mimeTypes(new String[]{"text/plain","application/json"}),new String[]{"text/plain","application/json"});
  check(ManagerFilePolicy.mimeTypes(null),new String[]{"text/plain","application/json"});
  System.out.println("ManagerFilePolicy: 4 cases passed");
 }
 private static void check(String[] actual,String[] expected){if(!Arrays.equals(actual,expected))throw new AssertionError(Arrays.toString(actual));}
}
