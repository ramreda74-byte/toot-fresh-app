package jo.tootfresh.nearby;
import android.app.Application;
import android.content.Intent;
import com.onesignal.OneSignal;
public class TootApplication extends Application {
 @Override public void onCreate() {
  super.onCreate();
  OneSignal.initWithContext(this,"bc1f0643-2dfb-473f-ba92-950d01940805");
  PushBridge.apply(this);
  OneSignal.getNotifications().addClickListener(event -> {
   Intent i=new Intent(this,MainActivity.class).putExtra("open_orders",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
   startActivity(i);
  });
 }
}
