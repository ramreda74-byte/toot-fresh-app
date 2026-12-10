package jo.tootfresh.nearby;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationManager;

import com.google.androidbrowserhelper.locationdelegation.LocationDelegationExtraCommandHandler;
import com.google.androidbrowserhelper.trusted.DelegationService;

/**
 * Receives the website's notifications from Chrome and shows them as this app's own,
 * on the high-importance channel so they appear as heads-up alerts.
 * Also lets the website use the location permission granted to the app.
 */
public class TootDelegationService extends DelegationService {

    public TootDelegationService() {
        super();
        registerExtraCommandHandler(new LocationDelegationExtraCommandHandler());
    }

    @SuppressLint("MissingPermission") // AlertChannel.enabled() checks POST_NOTIFICATIONS first.
    @Override
    public boolean onNotifyNotificationWithChannel(
            String platformTag, int platformId, Notification notification, String channelName) {
        if (!AlertChannel.enabled(this)) return false;
        AlertChannel.ensure(this);
        Notification.Builder builder = Notification.Builder.recoverBuilder(this, notification);
        builder.setChannelId(AlertChannel.ID);
        builder.setCategory(Notification.CATEGORY_MESSAGE);
        if (notification.getGroupAlertBehavior() == Notification.GROUP_ALERT_SUMMARY) {
            builder.setGroupAlertBehavior(Notification.GROUP_ALERT_ALL);
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm == null) return false;
        nm.notify(platformTag, platformId, builder.build());
        return true;
    }

    @SuppressLint("MissingPermission")
    @Override
    public boolean onAreNotificationsEnabled(String channelName) {
        return AlertChannel.enabled(this);
    }
}
