package jo.tootfresh.nearby;
import android.content.Context;
import android.content.SharedPreferences;
import com.onesignal.OneSignal;
import org.json.JSONObject;
final class PushBridge {
 static boolean wanted(Context c){return StoreApi.prefs(c).getBoolean("order_notices",false)&&Nearby.notices(c);}
 static void apply(Context c){
  try {
   if(wanted(c))OneSignal.getUser().getPushSubscription().optIn();
   else OneSignal.getUser().getPushSubscription().optOut();
  }catch(Exception e){android.util.Log.w("TOOT-PUSH","Subscription setup failed",e);}
 }
 static String id(Context c){
  if(!wanted(c))return "";
  try {
   String id=OneSignal.getUser().getPushSubscription().getId();
   String token=OneSignal.getUser().getPushSubscription().getToken();
   return OneSignal.getUser().getPushSubscription().getOptedIn()&&token!=null&&!token.isEmpty()&&id!=null&&id.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")?id:"";
  }catch(Exception e){return "";}
 }
 static Object orderID(Context c){String id=id(c);return id.isEmpty()?JSONObject.NULL:id;}
 static synchronized void sync(Context c,String token){
  String id=id(c);SharedPreferences p=StoreApi.prefs(c);
  if(wanted(c)&&id.isEmpty())return;
  if(id.equals(p.getString("registered_push_id","__unknown__")))return;
  try {
   StoreApi.request("push",token,StoreApi.obj("id",id.isEmpty()?JSONObject.NULL:id));
   p.edit().putString("registered_push_id",id).apply();
  }catch(Exception e){android.util.Log.w("TOOT-PUSH","Server subscription registration failed",e);}
 }
 static String status(Context c){
  if(!wanted(c))return "الإشعارات غير مفعّلة";
  String id=id(c);
  if(id.isEmpty())return "بانتظار تسجيل الجهاز في خدمة الإشعارات";
  return id.equals(StoreApi.prefs(c).getString("registered_push_id",""))?"تم تسجيل الجهاز لدى الخادم — يلزم اختبار وصول إشعار":"بانتظار ربط الجهاز بالخادم";
 }
}
