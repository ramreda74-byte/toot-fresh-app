package jo.tootfresh.nearby;

import android.app.Notification;
import android.app.NotificationManager;
import android.os.Bundle;
import androidx.annotation.NonNull;
import com.google.androidbrowserhelper.trusted.DelegationService;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Receives the site's web-push notifications from Chrome and re-posts them on the
 * Toot Fresh high-importance channel (sound + heads-up). Order "باقي N دقائق" messages
 * get a live countdown timer inside the notification.
 */
public class TootDelegationService extends DelegationService {
  private static final Pattern LEFT = Pattern.compile("باقي\\s*(\\d+)?\\s*(دقيقتين|دقائق|دقيقة)");

  static long minutesLeft(String text) {
    if (text == null) return -1;
    Matcher m = LEFT.matcher(text);
    if (!m.find()) return -1;
    if ("دقيقتين".equals(m.group(2))) return 2;
    if (m.group(1) == null) return 1;
    try { return Long.parseLong(m.group(1)); } catch (NumberFormatException e) { return -1; }
  }

  @Override
  public boolean onNotifyNotificationWithChannel(@NonNull String platformTag, int platformId,
      @NonNull Notification notification, @NonNull String channelName) {
    NotificationManager nm = getSystemService(NotificationManager.class);
    if (nm == null || !nm.areNotificationsEnabled()) return false;
    try {
      Alerts.ensureChannel(this);
      Bundle x = notification.extras;
      CharSequence title = x == null ? null : x.getCharSequence(Notification.EXTRA_TITLE);
      CharSequence body = x == null ? null : x.getCharSequence(Notification.EXTRA_TEXT);
      String text = body == null ? "" : body.toString();
      Notification.Builder b = new Notification.Builder(this, Alerts.CHANNEL)
          .setSmallIcon(R.drawable.ic_notice)
          .setColor(0xFFD4478F)
          .setContentTitle(title == null ? "توت فريش" : title)
          .setContentText(text)
          .setStyle(new Notification.BigTextStyle().bigText(text))
          .setContentIntent(notification.contentIntent)
          .setDeleteIntent(notification.deleteIntent)
          .setAutoCancel(true)
          .setCategory(Notification.CATEGORY_STATUS);
      if (notification.getLargeIcon() != null) b.setLargeIcon(notification.getLargeIcon());
      long left = minutesLeft(text);
      boolean firstAlert = text.contains("تم قبول") || text.contains("تم استلام");
      if (left > 0) {
        // Live countdown shown inside the notification until the estimated ready time.
        b.setUsesChronometer(true).setChronometerCountDown(true)
            .setWhen(System.currentTimeMillis() + left * 60_000L).setShowWhen(true)
            .setSubText("الوقت المتبقي للتجهيز")
            .setOnlyAlertOnce(!firstAlert);
      }
      nm.notify(platformTag, platformId, b.build());
      return true;
    } catch (RuntimeException e) {
      return super.onNotifyNotificationWithChannel(platformTag, platformId, notification, channelName);
    }
  }
}
