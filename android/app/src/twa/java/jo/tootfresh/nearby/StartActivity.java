package jo.tootfresh.nearby;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.androidbrowserhelper.trusted.LauncherActivity;

/**
 * First screen of the app. On first open it asks, in one flow, for notifications and
 * then location ("all the time") so the shop-nearby alert works. Afterwards it opens
 * the Toot Fresh site in full screen (Trusted Web Activity).
 */
public class StartActivity extends Activity {
  private static final int REQ_NOTIF = 1, REQ_LOC = 2, REQ_BG = 3;
  private TextView title, desc;
  private Button action;
  private int step;

  private SharedPreferences prefs() { return getSharedPreferences("toot", MODE_PRIVATE); }

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    Alerts.ensureChannel(this);
    if (prefs().getBoolean("onboarded_226", false)) { openSite(); return; }
    buildUi();
  }

  private int dp(float v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }

  private void buildUi() {
    getWindow().setStatusBarColor(Color.rgb(27, 9, 21));
    getWindow().setNavigationBarColor(Color.rgb(27, 9, 21));
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setGravity(Gravity.CENTER);
    root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    root.setBackgroundColor(Color.rgb(27, 9, 21));
    root.setPadding(dp(22), dp(22), dp(22), dp(22));

    LinearLayout card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setGravity(Gravity.CENTER_HORIZONTAL);
    card.setPadding(dp(22), dp(28), dp(22), dp(18));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(Color.rgb(43, 17, 37));
    bg.setCornerRadius(dp(26));
    bg.setStroke(dp(1), Color.rgb(78, 36, 67));
    card.setBackground(bg);

    TextView bell = new TextView(this);
    bell.setText("🔔");
    bell.setTextSize(52);
    bell.setGravity(Gravity.CENTER);
    card.addView(bell);

    title = new TextView(this);
    title.setText("فعّل كل الإشعارات");
    title.setTextColor(Color.WHITE);
    title.setTextSize(24);
    title.setTypeface(Typeface.DEFAULT_BOLD);
    title.setGravity(Gravity.CENTER);
    title.setPadding(0, dp(6), 0, dp(8));
    card.addView(title);

    desc = new TextView(this);
    desc.setText("عشان يوصلك كل جديد من توت فريش: العروض الحصرية، وجاهزية طلبك بعدّاد مباشر، وهدايا بطاقة الولاء، وتنبيه لما تكون قريب من المحل.");
    desc.setTextColor(Color.rgb(199, 163, 183));
    desc.setTextSize(15);
    desc.setGravity(Gravity.CENTER);
    desc.setLineSpacing(0, 1.3f);
    card.addView(desc);

    action = new Button(this);
    action.setText("فعّل كل الإشعارات");
    action.setAllCaps(false);
    action.setTextColor(Color.WHITE);
    action.setTextSize(17);
    action.setTypeface(Typeface.DEFAULT_BOLD);
    GradientDrawable btn = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
        new int[] {Color.rgb(212, 71, 143), Color.rgb(169, 45, 111)});
    btn.setCornerRadius(dp(16));
    action.setBackground(btn);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(54));
    lp.topMargin = dp(20);
    card.addView(action, lp);
    action.setOnClickListener(v -> next());

    TextView later = new TextView(this);
    later.setText("لاحقًا");
    later.setTextColor(Color.rgb(199, 163, 183));
    later.setGravity(Gravity.CENTER);
    later.setPadding(0, dp(14), 0, dp(4));
    later.setOnClickListener(v -> finishOnboarding());
    card.addView(later);

    root.addView(card, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    setContentView(root);
  }

  private boolean has(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }

  /** notifications → location → location all the time → open the site */
  private void next() {
    if (step == 0) {
      step = 1;
      if (Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS)) {
        requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        return;
      }
    }
    if (step == 1) {
      step = 2;
      if (!Nearby.fg(this)) {
        requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOC);
        return;
      }
    }
    if (step == 2) {
      step = 3;
      if (Nearby.fg(this) && !Nearby.bg(this)) {
        title.setText("آخر خطوة 📍");
        desc.setText("اختار «السماح طوال الوقت» عشان يوصلك تنبيه لما تقرّب من توت فريش، حتى لو التطبيق مسكّر.");
        action.setText("السماح طوال الوقت");
        action.setOnClickListener(v -> requestPermissions(new String[] {Manifest.permission.ACCESS_BACKGROUND_LOCATION}, REQ_BG));
        return;
      }
    }
    finishOnboarding();
  }

  @Override
  public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
    super.onRequestPermissionsResult(code, perms, results);
    if (code == REQ_BG) { finishOnboarding(); return; }
    next();
  }

  private void finishOnboarding() {
    prefs().edit().putBoolean("onboarded_226", true).apply();
    openSite();
  }

  private void openSite() {
    Nearby.register(this);
    // Start the TWA launcher in its own task. Without NEW_TASK the launcher restarts itself
    // in a new task, and that second copy sees a "TWA already running" counter and closes,
    // which made the app exit right after it opened.
    Intent i = new Intent(this, LauncherActivity.class)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    if (getIntent() != null && getIntent().getData() != null) i.setData(getIntent().getData());
    startActivity(i);
    finish();
    overridePendingTransition(0, 0);
  }
}
