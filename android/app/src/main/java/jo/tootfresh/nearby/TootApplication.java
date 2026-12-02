package jo.tootfresh.nearby;
import android.app.Application;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import com.onesignal.OneSignal;
public class TootApplication extends Application {
 static volatile boolean ready=false;
 static String active="";
 static final Handler main=new Handler(Looper.getMainLooper());
 @Override public void onCreate(){
  super.onCreate();
  String cached=StoreApi.prefs(this).getString("staging_push_app","");
  if(valid(cached))init(cached);
  new Thread(()->{try{
   org.json.JSONObject c=StoreApi.request("v7/config","",null);
   if(!c.optBoolean("enabled")||!"staging".equals(c.optString("mode")))return;
   String id=c.optString("pushAppId","");
   if(valid(id))main.post(()->{if(active.isEmpty()||active.equals(id))init(id);});
  }catch(Exception ignored){}},"toot-staging-config").start();
 }
 static boolean valid(String x){return x!=null&&x.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");}
 void init(String id){if(ready)return;try{
  OneSignal.initWithContext(this,id);active=id;ready=true;
  StoreApi.prefs(this).edit().putString("staging_push_app",id).apply();
  PushBridge.apply(this);
  OneSignal.getNotifications().addClickListener(event->{
   Intent i=new Intent(this,MainActivity.class).putExtra("open_orders",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
   startActivity(i);
  });
 }catch(Exception e){android.util.Log.w("TOOT-STAGING","Push initialization unavailable",e);}}
}
