package jo.tootfresh.nearby;

import android.app.Notification;
import android.app.NotificationManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.widget.RemoteViews;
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
        // Big live countdown inside the notification (visible collapsed and in the heads-up
        // banner), pinned in the shade until the order is ready or the estimate passes.
        long ms = left * 60_000L;
        RemoteViews rv = new RemoteViews(getPackageName(), R.layout.notif_countdown);
        rv.setTextViewText(R.id.n_title, title == null ? "توت فريش" : title);
        rv.setTextViewText(R.id.n_text, text);
        rv.setChronometer(R.id.n_timer, SystemClock.elapsedRealtime() + ms, null, true);
        rv.setChronometerCountDown(R.id.n_timer, true);
        b.setUsesChronometer(true).setChronometerCountDown(true)
            .setWhen(System.currentTimeMillis() + ms).setShowWhen(true)
            .setStyle(new Notification.DecoratedCustomViewStyle())
            .setCustomContentView(rv).setCustomHeadsUpContentView(rv).setCustomBigContentView(rv)
            .setOngoing(true).setAutoCancel(false)
            .setTimeoutAfter(ms + 20 * 60_000L)
            .setOnlyAlertOnce(!firstAlert);
      }
      nm.notify(platformTag, platformId, b.build());
      return true;
    } catch (RuntimeException e) {
      return super.onNotifyNotificationWithChannel(platformTag, platformId, notification, channelName);
    }
  }
}
