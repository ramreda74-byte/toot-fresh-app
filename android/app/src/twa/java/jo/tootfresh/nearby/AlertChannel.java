package jo.tootfresh.nearby;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

/**
 * One high-importance channel for every TOOT FRESH notification (order ready, offers, loyalty),
 * so they pop up at the top of the screen as heads-up notifications.
 */
final class AlertChannel {
    static final String ID = "toot_fresh_alerts_high";

    private AlertChannel() {}

    /** Creates the channel once. Android keeps the user's own changes to it after that. */
    static void ensure(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm == null || nm.getNotificationChannel(ID) != null) return;
        NotificationChannel channel = new NotificationChannel(
                ID, context.getString(R.string.channel_name), NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription(context.getString(R.string.channel_desc));
        channel.enableVibration(true);
        channel.enableLights(true);
        channel.setLightColor(0xFFD4478F);
        channel.setShowBadge(true);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(channel);
        // Version 2.2.6 let the browser create a normal-importance channel; remove it so the
        // phone's settings show only the new heads-up channel.
        for (NotificationChannel old : nm.getNotificationChannels()) {
            String oldId = old.getId();
            if (!ID.equals(oldId)
                    && (oldId.endsWith("_channel_id") || oldId.endsWith("_channel_id_high_pri"))) {
                nm.deleteNotificationChannel(oldId);
            }
        }
    }

    /** True when the app may post notifications and the user has not switched this channel off. */
    static boolean enabled(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm == null || !nm.areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = nm.getNotificationChannel(ID);
            return channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
        }
        return true;
    }
}
