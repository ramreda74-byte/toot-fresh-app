package jo.tootfresh.nearby;
import androidx.annotation.Keep;
import com.onesignal.notifications.INotificationReceivedEvent;
import com.onesignal.notifications.INotificationServiceExtension;
@Keep public class OrderPushExtension implements INotificationServiceExtension {
 @Override public void onNotificationReceived(INotificationReceivedEvent event){
  // Keep the original push intact. Fetch authoritative state to update the native countdown.
  try{OrderWorker.refresh(event.getContext().getApplicationContext());}
  catch(Exception e){android.util.Log.w("TOOT-PUSH","Order refresh scheduling failed",e);}
 }
}
