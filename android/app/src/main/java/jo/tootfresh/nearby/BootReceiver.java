package jo.tootfresh.nearby;
import android.content.*;
public class BootReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){
  if(!Nearby.enabled(c)||!Nearby.foreground(c)||!Nearby.background(c))return;
  PendingResult result=goAsync();
  try{Nearby.register(c).addOnCompleteListener(t->{Nearby.prefs(c).edit().putBoolean("registered",t.isSuccessful()).apply();result.finish();});}catch(Exception e){Nearby.prefs(c).edit().putBoolean("registered",false).apply();result.finish();}
 }
}
