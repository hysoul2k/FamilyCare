package vn.familycare.parent;
import java.util.Locale;

/** The dashboard supports raster avatars and explicit TXT/JSON imports. */
public final class ManagerFilePolicy {
 private ManagerFilePolicy() {}
 public static String[] mimeTypes(String[] accepted) {
  if(accepted!=null)for(String entry:accepted){
   String value=entry==null?"":entry.trim().toLowerCase(Locale.ROOT);
   if(value.startsWith("image/")||value.equals(".jpg")||value.equals(".jpeg")||value.equals(".png")||value.equals(".webp"))return new String[]{"image/jpeg","image/png","image/webp"};
  }
  return new String[]{"text/plain","application/json"};
 }
}
