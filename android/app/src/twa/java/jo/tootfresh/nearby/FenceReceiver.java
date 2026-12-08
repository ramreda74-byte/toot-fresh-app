package jo.tootfresh.nearby;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofencingEvent;

public class FenceReceiver extends BroadcastReceiver {
  private static final long QUIET = 6 * 60 * 60 * 1000L;

  @Override
  public void onReceive(Context c, Intent intent) {
    GeofencingEvent e = GeofencingEvent.fromIntent(intent);
    if (e == null || e.hasError() || e.getGeofenceTransition() != Geofence.GEOFENCE_TRANSITION_ENTER) return;
    SharedPreferences p = c.getSharedPreferences("toot", Context.MODE_PRIVATE);
    long now = System.currentTimeMillis();
    if (now - p.getLong("last_near", 0) < QUIET) return;
    p.edit().putLong("last_near", now).apply();
    NotificationManager nm = c.getSystemService(NotificationManager.class);
    if (nm == null || !nm.areNotificationsEnabled()) return;
    Alerts.ensureChannel(c);
    Intent open = new Intent(c, StartActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    PendingIntent pi = PendingIntent.getActivity(c, 8, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    Notification n = new Notification.Builder(c, Alerts.CHANNEL)
        .setSmallIcon(R.drawable.ic_notice).setColor(0xFFD4478F)
        .setContentTitle("أنت قريب من توت فريش 😋")
        .setContentText("مرّ علينا! وافل، كريب، كوكتيلات وقهوة طازة بانتظارك")
        .setStyle(new Notification.BigTextStyle().bigText("مرّ علينا! وافل، كريب، كوكتيلات وقهوة طازة بانتظارك"))
        .setContentIntent(pi).setAutoCancel(true).build();
    nm.notify("toot-near", 1, n);
  }
}
