package jo.tootfresh.nearby;
import android.app.*;
import android.content.*;
import androidx.work.*;
import java.util.concurrent.TimeUnit;
public class ReminderWorker extends Worker {
 static final String CHANNEL="toot-reminders",WORK="toot-reminder-3-days";
 public ReminderWorker(Context c,WorkerParameters p){super(c,p);}
 static final String LAST="marketing_last_order_at";
 static void onOrder(Context c){StoreApi.prefs(c).edit().putLong(LAST,System.currentTimeMillis()).apply();if(StoreApi.prefs(c).getBoolean("marketing_notices",false)){WorkManager.getInstance(c).cancelUniqueWork(WORK);schedule(c,true);}}
 static void schedule(Context c,boolean on){
  StoreApi.prefs(c).edit().putBoolean("marketing_notices",on).apply();
  WorkManager wm=WorkManager.getInstance(c);
  if(!on){wm.cancelUniqueWork(WORK);c.getSystemService(NotificationManager.class).cancel(303);return;}
  PeriodicWorkRequest req=new PeriodicWorkRequest.Builder(ReminderWorker.class,2,TimeUnit.DAYS).setInitialDelay(2,TimeUnit.DAYS).build();
  wm.enqueueUniquePeriodicWork(WORK,ExistingPeriodicWorkPolicy.KEEP,req);
 }
 @Override public Result doWork(){
  Context c=getApplicationContext();
  if(!StoreApi.prefs(c).getBoolean("marketing_notices",false)||!Nearby.notices(c))return Result.success();
  long last=StoreApi.prefs(c).getLong(LAST,0);if(last>0&&System.currentTimeMillis()-last<TimeUnit.DAYS.toMillis(2))return Result.success();
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel(CHANNEL,"تذكيرات توت فريش",NotificationManager.IMPORTANCE_DEFAULT));
  Intent intent=new Intent(c,MainActivity.class).putExtra("open_menu",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  PendingIntent pi=PendingIntent.getActivity(c,303,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_notice).setContentTitle("TOOT FRESH").setContentText("اشتقنالك! وجودك بعيلة توت فريش بسعدنا، وأهلًا وسهلًا فيك دايمًا ❤️").setStyle(new Notification.BigTextStyle().bigText("اشتقنالك! وجودك بعيلة توت فريش بسعدنا، وأهلًا وسهلًا فيك دايمًا ❤️")).setContentIntent(pi).setAutoCancel(true).build();
  nm.notify(303,n);return Result.success();
 }
}
