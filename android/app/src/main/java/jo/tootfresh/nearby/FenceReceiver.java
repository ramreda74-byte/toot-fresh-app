package jo.tootfresh.nearby;
import android.content.*;
import com.google.android.gms.location.*;
public class FenceReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){
  if(!Nearby.enabled(c)||!Nearby.foreground(c)||!Nearby.background(c))return;
  GeofencingEvent e=GeofencingEvent.fromIntent(i);
  if(e==null||e.hasError()||e.getGeofenceTransition()!=Geofence.GEOFENCE_TRANSITION_ENTER||e.getTriggeringGeofences()==null)return;
  for(Geofence f:e.getTriggeringGeofences())if(Nearby.ID.equals(f.getRequestId())){Nearby.notify(c,false);break;}
 }
}
