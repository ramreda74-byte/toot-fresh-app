package jo.tootfresh.nearby;
import android.content.Context;
import android.content.SharedPreferences;
import com.onesignal.OneSignal;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.common.ConnectionResult;
import org.json.JSONObject;
final class PushBridge {
 private static long lastRetry=0;
 static void retryIfNeeded(Context c){long now=android.os.SystemClock.elapsedRealtime();if(wanted(c)&&id(c).isEmpty()&&(lastRetry==0||now-lastRetry>=15000)){lastRetry=now;apply(c);}}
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
  // The existing Pages API accepts the customer's subscription ID on the order itself.
  // /api/push rejects non-null IDs and is not a customer registration endpoint.
  // Do not report a successful server registration based on that endpoint.
 }
 static String status(Context c){
  if(!wanted(c))return "الإشعارات غير مفعّلة";
  String id=id(c);
  if(id.isEmpty()){
   int gms=GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(c);
   if(gms!=ConnectionResult.SUCCESS)return "إذن الإشعارات مفعّل؛ خدمات Google Play غير جاهزة (رمز "+gms+"). يمكنك الطلب ومتابعة حالته، لكن التنبيهات الفورية غير مضمونة.";
   try{String token=OneSignal.getUser().getPushSubscription().getToken();String sub=OneSignal.getUser().getPushSubscription().getId();if(token==null||token.isEmpty())return "إذن الإشعارات مفعّل؛ بانتظار رمز FCM من خدمة الإشعارات. الطلب متاح.";if(sub==null||sub.isEmpty())return "رمز FCM متاح؛ بانتظار معرّف اشتراك OneSignal. الطلب متاح.";}catch(Exception ignored){}
   return "بانتظار اكتمال اشتراك OneSignal. الطلب متاح، مع متابعة احتياطية للحالة.";
  }
  return "الجهاز جاهز لدى OneSignal — يُربط بالطلب عند الإرسال. يلزم اختبار وصول الإشعار.";
 }
}
