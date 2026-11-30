package jo.tootfresh.nearby;
import android.app.*;
import android.content.*;
import androidx.work.*;
import org.json.*;
import java.util.concurrent.TimeUnit;
public class OrderWorker extends Worker{
 static final String CHANNEL="toot-order-v2";
 public OrderWorker(Context c,WorkerParameters p){super(c,p);}
 static void schedule(Context c,boolean on){
  StoreApi.prefs(c).edit().putBoolean("order_notices",on).apply();
  WorkManager w=WorkManager.getInstance(c);
  if(!on){w.cancelUniqueWork("toot-orders");return;}
  PeriodicWorkRequest r=new PeriodicWorkRequest.Builder(OrderWorker.class,15,TimeUnit.MINUTES).setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build();
  w.enqueueUniquePeriodicWork("toot-orders",ExistingPeriodicWorkPolicy.KEEP,r);
 }
 @Override public Result doWork(){Context c=getApplicationContext();if(!StoreApi.prefs(c).getBoolean("order_notices",false)||StoreApi.token(c).isEmpty())return Result.success();try{PushBridge.sync(c,StoreApi.token(c));check(c,StoreApi.request("me",StoreApi.token(c),null));return Result.success();}catch(Exception e){return Result.retry();}}
 static synchronized void check(Context c,JSONObject data){
  if(!StoreApi.prefs(c).getBoolean("order_notices",false)||!Nearby.notices(c))return;
  JSONArray a=data.optJSONArray("orders");if(a==null)return;
  SharedPreferences p=StoreApi.prefs(c);SharedPreferences.Editor edit=p.edit();
  NotificationManager n=c.getSystemService(NotificationManager.class);n.createNotificationChannel(new NotificationChannel(CHANNEL,"حالة الطلبات",NotificationManager.IMPORTANCE_HIGH));
  long now=data.optLong("server_now",System.currentTimeMillis());
  for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;String id=o.optString("id");if(id.isEmpty())continue;
   JSONObject d=o.optJSONObject("details");String state=StoreApi.status(o);String code=o.optString("status")+"/"+(d==null?"":d.optString("stage"));
   if(o.optString("status").equals("approved")&&d!=null&&d.optString("stage").equals("preparing")&&d.optLong("eta_at")>0&&d.optLong("eta_at")<=now){state="انتهى وقت التجهيز المتوقع — تحقق من حالة الطلب";code+="/eta";}
   String key="orderstate-"+id,old=p.getString(key,"");edit.putString(key,code);
   if(old.isEmpty()||old.equals(code)||o.optString("status").equals("pending"))continue;
   Intent intent=new Intent(c,MainActivity.class).putExtra("open_orders",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
   PendingIntent pi=PendingIntent.getActivity(c,id.hashCode(),intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   n.notify(id.hashCode(),new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_notice).setContentTitle("TOOT FRESH").setContentText(state).setAutoCancel(true).setContentIntent(pi).build());
  }edit.apply();
 }
}
