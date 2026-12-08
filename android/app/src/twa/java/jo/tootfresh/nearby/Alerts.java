package jo.tootfresh.nearby;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.net.Uri;

/** One high-importance channel with the Toot Fresh chime: heads-up banners with sound. */
final class Alerts {
  static final String CHANNEL = "toot_alerts_v1";
  private Alerts() {}

  static void ensureChannel(Context c) {
    NotificationManager nm = c.getSystemService(NotificationManager.class);
    if (nm == null || nm.getNotificationChannel(CHANNEL) != null) return;
    NotificationChannel ch = new NotificationChannel(CHANNEL, "عروض وطلبات توت فريش", NotificationManager.IMPORTANCE_HIGH);
    ch.setDescription("العروض، حالة الطلب، وتنبيه القرب من المحل");
    Uri sound = Uri.parse("android.resource://" + c.getPackageName() + "/" + R.raw.toot_chime);
    ch.setSound(sound, new AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
    ch.enableVibration(true);
    ch.setVibrationPattern(new long[] {0, 180, 120, 180});
    ch.enableLights(true);
    ch.setLightColor(Color.rgb(212, 71, 143));
    ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
    nm.createNotificationChannel(ch);
  }
}
