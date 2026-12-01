package jo.tootfresh.nearby;
import android.app.*;
import android.content.*;
import androidx.work.*;
import org.json.*;
import java.util.concurrent.TimeUnit;
public class OrderWorker extends Worker{
 static final String CHANNEL="toot-order-v2", TAG="toot-order-sync";
 public OrderWorker(Context c,WorkerParameters p){super(c,p);}
 static Constraints network(){return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();}
 static void schedule(Context c,boolean on){
  StoreApi.prefs(c).edit().putBoolean("order_notices",on).apply();
  WorkManager w=WorkManager.getInstance(c);
  if(!on){
   w.cancelUniqueWork("toot-orders");w.cancelAllWorkByTag(TAG);
   NotificationManager nm=c.getSystemService(NotificationManager.class);
   for(android.service.notification.StatusBarNotification x:nm.getActiveNotifications())if(CHANNEL.equals(x.getNotification().getChannelId()))nm.cancel(x.getId());
   return;
  }
  PeriodicWorkRequest r=new PeriodicWorkRequest.Builder(OrderWorker.class,15,TimeUnit.MINUTES).setConstraints(network()).build();
  w.enqueueUniquePeriodicWork("toot-orders",ExistingPeriodicWorkPolicy.KEEP,r);
 }
 static void refresh(Context c){
  if(!PushBridge.wanted(c)||StoreApi.token(c).isEmpty())return;
  OneTimeWorkRequest.Builder builder=new OneTimeWorkRequest.Builder(OrderWorker.class).setConstraints(network()).addTag(TAG);
  if(android.os.Build.VERSION.SDK_INT>=31)builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST);
  OneTimeWorkRequest req=builder.build();
  WorkManager.getInstance(c).enqueue(req);
 }
 static void expiry(Context c,String id,long remaining){
  OneTimeWorkRequest r=new OneTimeWorkRequest.Builder(OrderWorker.class).setConstraints(network()).setInitialDelay(remaining,TimeUnit.MILLISECONDS).addTag(TAG).build();
  WorkManager.getInstance(c).enqueueUniqueWork("toot-eta-"+id,ExistingWorkPolicy.REPLACE,r);
 }
 @Override public Result doWork(){
  Context c=getApplicationContext();if(!PushBridge.wanted(c)||StoreApi.token(c).isEmpty())return Result.success();
  try{PushBridge.sync(c,StoreApi.token(c));check(c,StoreApi.request("me",StoreApi.token(c),null));return Result.success();}catch(Exception e){return Result.retry();}
 }
 static synchronized void check(Context c,JSONObject data){
  if(!PushBridge.wanted(c))return;
  JSONArray a=data.optJSONArray("orders");if(a==null)return;
  SharedPreferences p=StoreApi.prefs(c);SharedPreferences.Editor edit=p.edit();
  NotificationManager n=c.getSystemService(NotificationManager.class);n.createNotificationChannel(new NotificationChannel(CHANNEL,"حالة الطلبات",NotificationManager.IMPORTANCE_HIGH));
  long now=data.optLong("server_now",System.currentTimeMillis());
  for(int i=0;i<a.length();i++){
   JSONObject o=a.optJSONObject(i);if(o==null)continue;String id=o.optString("id");if(id.isEmpty())continue;
   JSONObject d=o.optJSONObject("details");String state=StoreApi.status(o),stage=d==null?"":d.optString("stage");long eta=d==null?0:d.optLong("eta_at");
   boolean preparing=o.optString("status").equals("approved")&&stage.equals("preparing")&&eta>0;
   long remaining=preparing?Math.max(0,eta-now):0;
   String code=o.optString("status")+"/"+stage+(preparing?"/"+eta+(remaining==0?"/elapsed":""):"");
   String key="orderstate-"+id,old=p.getString(key,"");edit.putString(key,code);
   if(old.equals(code)||o.optString("status").equals("pending"))continue;
   if(old.isEmpty()&&!preparing)continue;
   Intent intent=new Intent(c,MainActivity.class).putExtra("open_orders",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
   PendingIntent pi=PendingIntent.getActivity(c,id.hashCode(),intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   Notification.Builder b=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_notice).setContentTitle("TOOT FRESH").setContentText(state).setContentIntent(pi).setOnlyAlertOnce(true).setAutoCancel(true);
   if(preparing&&remaining>0){
    b.setContentTitle("تم قبول طلبك — قيد التجهيز").setContentText("الوقت المتبقي للتجهيز: "+Math.max(1,(remaining+59999)/60000)+" دقيقة. أهلًا وسهلًا فيك!").setCategory(Notification.CATEGORY_PROGRESS).setVisibility(Notification.VISIBILITY_PUBLIC).setWhen(System.currentTimeMillis()+remaining).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true).setOngoing(true).setAutoCancel(false).setTimeoutAfter(remaining);
    expiry(c,id,remaining);
   }else{
    if(preparing)b.setContentText("انتهى وقت التجهيز المتوقع — تحقق من حالة الطلب");
    else if(stage.equals("ready")){String msg=(d!=null&&d.optString("area").equals("pickup")?"طلبك جاهز للاستلام.":"طلبك جاهز للتوصيل.")+" صحتين وعافية! شكرًا لاختيارك توت فريش، بنستناك تزورنا قريب.";b.setContentTitle("TOOT FRESH — طلبك جاهز").setContentText(msg).setStyle(new Notification.BigTextStyle().bigText(msg));}
    else if(stage.equals("delivered")){String msg="تم تسليم طلبك. صحتين وعافية! شكرًا لاختيارك توت فريش، بنستناك مرة ثانية قريب.";b.setContentText(msg).setStyle(new Notification.BigTextStyle().bigText(msg));}
    // Replacing the same notification removes the countdown. Ready is only shown when the server confirms it.
    if(!preparing)WorkManager.getInstance(c).cancelUniqueWork("toot-eta-"+id);
    b.setOnlyAlertOnce(false);
   }
   n.notify(id.hashCode(),b.build());
  }
  edit.apply();
 }
}
