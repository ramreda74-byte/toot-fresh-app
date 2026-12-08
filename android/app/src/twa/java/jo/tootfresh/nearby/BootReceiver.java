package jo.tootfresh.nearby;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Geofences are cleared on reboot and app update; register again. */
public class BootReceiver extends BroadcastReceiver {
  @Override
  public void onReceive(Context c, Intent i) {
    Nearby.register(c);
  }
}
