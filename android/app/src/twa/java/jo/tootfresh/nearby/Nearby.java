package jo.tootfresh.nearby;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofencingRequest;
import com.google.android.gms.location.LocationServices;

/** Geofence around the shop: notifies when a customer comes within 150 m. */
final class Nearby {
  static final double LAT = 32.638812, LON = 35.986756;
  static final float RADIUS = 150f;
  private Nearby() {}

  static boolean fg(Context c) {
    return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
  }

  static boolean bg(Context c) {
    return Build.VERSION.SDK_INT < 29
        || c.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED;
  }

  static PendingIntent pending(Context c) {
    Intent i = new Intent(c, FenceReceiver.class);
    return PendingIntent.getBroadcast(c, 7, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
  }

  @SuppressLint("MissingPermission")
  static void register(Context c) {
    if (!fg(c) || !bg(c)) return;
    try {
      Geofence fence = new Geofence.Builder().setRequestId("toot-shop")
          .setCircularRegion(LAT, LON, RADIUS)
          .setExpirationDuration(Geofence.NEVER_EXPIRE)
          .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER)
          .setNotificationResponsiveness(60_000)
          .build();
      GeofencingRequest req = new GeofencingRequest.Builder()
          .setInitialTrigger(0).addGeofence(fence).build();
      LocationServices.getGeofencingClient(c).addGeofences(req, pending(c));
    } catch (RuntimeException ignored) {
      // Play services missing or location off: the rest of the app keeps working.
    }
  }
}
