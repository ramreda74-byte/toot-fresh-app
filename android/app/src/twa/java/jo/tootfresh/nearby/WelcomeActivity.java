package jo.tootfresh.nearby;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Outline;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.TextView;

import com.google.androidbrowserhelper.trusted.LauncherActivity;

/**
 * First screen of the app. On first launch it explains, in Arabic, why TOOT FRESH needs
 * notifications and location, asks for notifications first and then location, and then opens
 * the shop. Later launches go straight to the shop.
 */
public class WelcomeActivity extends Activity {
    private static final String PREFS = "toot_welcome";
    private static final String KEY_DONE = "welcome_done_v1";
    private static final String KEY_ASKED_NOTIF = "asked_notifications";
    private static final String KEY_ASKED_LOC = "asked_location";
    private static final int REQ_NOTIF = 41;
    private static final int REQ_LOC = 42;

    private static final int STEP_NOTIF = 0;
    private static final int STEP_LOC = 1;
    private static final int STEP_GO = 2;

    private SharedPreferences prefs;
    private int step;
    private boolean notifDenied;
    private boolean returningFromSettings;

    private View cardNotif;
    private View cardLoc;
    private TextView statusNotif;
    private TextView statusLoc;
    private TextView hint;
    private Button action;
    private TextView later;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AlertChannel.ensure(this);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        if (prefs.getBoolean(KEY_DONE, false) || (notificationsOn() && locationOn())) {
            prefs.edit().putBoolean(KEY_DONE, true).apply();
            openShop();
            return;
        }

        setContentView(R.layout.activity_welcome);
        View root = findViewById(R.id.welcome_root);
        applySystemBarInsets(root);

        View logo = findViewById(R.id.welcome_logo);
        logo.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                float radius = 28 * view.getResources().getDisplayMetrics().density;
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });
        logo.setClipToOutline(true);

        cardNotif = findViewById(R.id.card_notif);
        cardLoc = findViewById(R.id.card_loc);
        statusNotif = findViewById(R.id.status_notif);
        statusLoc = findViewById(R.id.status_loc);
        hint = findViewById(R.id.welcome_hint);
        action = findViewById(R.id.welcome_action);
        later = findViewById(R.id.welcome_later);

        step = firstOpenStep(STEP_NOTIF);
        action.setOnClickListener(v -> onAction());
        later.setOnClickListener(v -> onLater());
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (returningFromSettings && action != null) {
            returningFromSettings = false;
            if (step == STEP_NOTIF && notificationsOn()) notifDenied = false;
            step = firstOpenStep(step);
            render();
        }
    }

    private void onAction() {
        switch (step) {
            case STEP_NOTIF:
                if (notificationsOn()) {
                    advance();
                } else if (canAskForNotifications()) {
                    prefs.edit().putBoolean(KEY_ASKED_NOTIF, true).apply();
                    requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
                } else {
                    openNotificationSettings();
                }
                break;
            case STEP_LOC:
                if (locationOn()) {
                    advance();
                } else if (canAskForLocation()) {
                    prefs.edit().putBoolean(KEY_ASKED_LOC, true).apply();
                    requestPermissions(new String[] {
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOC);
                } else {
                    openAppSettings();
                }
                break;
            default:
                finishWelcome();
        }
    }

    private void onLater() {
        if (step == STEP_GO) {
            finishWelcome();
            return;
        }
        notifDenied = false;
        step++;
        step = firstOpenStep(step);
        render();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQ_NOTIF) {
            if (notificationsOn()) {
                notifDenied = false;
                advance();
            } else {
                // Stay on this step once, so they can try again or choose "later".
                notifDenied = true;
                render();
            }
        } else if (requestCode == REQ_LOC) {
            // Location is optional for ordering: move on whatever they chose.
            advance();
        }
    }

    private void advance() {
        step = firstOpenStep(step + 1);
        render();
    }

    /** The first step from {@code from} onward whose permission is still missing. */
    private int firstOpenStep(int from) {
        int s = from;
        if (s <= STEP_NOTIF && notificationsOn()) s = STEP_LOC;
        if (s == STEP_LOC && locationOn()) s = STEP_GO;
        return Math.max(s, from);
    }

    private void render() {
        boolean notifOn = notificationsOn();
        boolean locOn = locationOn();
        boolean askedLoc = prefs.getBoolean(KEY_ASKED_LOC, false);

        statusNotif.setText(notifOn ? getString(R.string.welcome_on)
                : (notifDenied ? getString(R.string.welcome_off) : ""));
        statusNotif.setTextColor(notifOn ? 0xFF7BE0A5 : 0xFFFF8CC4);
        statusLoc.setText(locOn ? getString(R.string.welcome_on)
                : (askedLoc && step == STEP_GO ? getString(R.string.welcome_off) : ""));
        statusLoc.setTextColor(locOn ? 0xFF7BE0A5 : 0xFFFF8CC4);

        cardNotif.setBackgroundResource(step == STEP_NOTIF
                ? R.drawable.welcome_card_active : R.drawable.welcome_card);
        cardLoc.setBackgroundResource(step == STEP_LOC
                ? R.drawable.welcome_card_active : R.drawable.welcome_card);

        hint.setVisibility(step == STEP_NOTIF && notifDenied ? View.VISIBLE : View.GONE);
        hint.setText(R.string.welcome_notif_denied);

        switch (step) {
            case STEP_NOTIF:
                if (notifDenied) {
                    action.setText(canAskForNotifications()
                            ? R.string.welcome_btn_retry : R.string.welcome_btn_settings);
                } else {
                    action.setText(R.string.welcome_btn_notif);
                }
                later.setVisibility(View.VISIBLE);
                break;
            case STEP_LOC:
                action.setText(R.string.welcome_btn_loc);
                later.setVisibility(View.VISIBLE);
                break;
            default:
                action.setText(R.string.welcome_btn_go);
                later.setVisibility(View.GONE);
        }
    }

    private boolean notificationsOn() {
        return AlertChannel.enabled(this);
    }

    private boolean locationOn() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    /** Android 13+ shows the system dialog until the user refuses it twice. */
    private boolean canAskForNotifications() {
        if (Build.VERSION.SDK_INT < 33) return false;
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            return false; // Granted but switched off in settings: only the settings page can fix it.
        }
        return !prefs.getBoolean(KEY_ASKED_NOTIF, false)
                || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS);
    }

    private boolean canAskForLocation() {
        return !prefs.getBoolean(KEY_ASKED_LOC, false)
                || shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
                || shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION);
    }

    private void openNotificationSettings() {
        Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        openSettings(intent);
    }

    private void openAppSettings() {
        openSettings(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", getPackageName(), null)));
    }

    private void openSettings(Intent intent) {
        try {
            returningFromSettings = true;
            startActivity(intent);
        } catch (RuntimeException e) {
            returningFromSettings = false;
            advance();
        }
    }

    private void finishWelcome() {
        prefs.edit().putBoolean(KEY_DONE, true).apply();
        openShop();
    }

    /** Opens the shop website full screen (Trusted Web Activity). */
    private void openShop() {
        Intent intent = new Intent(this, LauncherActivity.class);
        startActivity(intent);
        finish();
        overridePendingTransition(0, 0);
    }

    /** Android 15 draws apps edge to edge: keep the content clear of the status and navigation bars. */
    private static void applySystemBarInsets(View root) {
        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int l, t, r, b;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                l = bars.left;
                t = bars.top;
                r = bars.right;
                b = bars.bottom;
            } else {
                l = insets.getSystemWindowInsetLeft();
                t = insets.getSystemWindowInsetTop();
                r = insets.getSystemWindowInsetRight();
                b = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(left + l, top + t, right + r, bottom + b);
            return insets;
        });
        root.requestApplyInsets();
    }
}
