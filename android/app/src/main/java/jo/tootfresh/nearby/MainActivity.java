package jo.tootfresh.nearby;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import androidx.browser.customtabs.CustomTabsIntent;
import androidx.browser.customtabs.CustomTabColorSchemeParams;
import android.content.pm.ResolveInfo;
public class MainActivity extends Activity {
 TextView status; Button enable; boolean busy=false; final int purple=0xff671b53;
 @Override public void onCreate(Bundle b){super.onCreate(b);Nearby.channel(this);
  ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.setBackgroundColor(0xfffff5fa);
  LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);col.setGravity(Gravity.CENTER_HORIZONTAL);col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);col.setPadding(dp(24),dp(40),dp(24),dp(32));sc.addView(col);setContentView(sc);
  if(Build.VERSION.SDK_INT>=30)sc.setOnApplyWindowInsetsListener((v,in)->{android.graphics.Insets bars=in.getInsets(WindowInsets.Type.systemBars());v.setPadding(0,bars.top,0,bars.bottom);return in;});
  ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_launcher);col.addView(logo,new LinearLayout.LayoutParams(dp(112),dp(112)));
  TextView title=text("TOOT FRESH",30);title.setTypeface(null,Typeface.BOLD);col.addView(title);col.addView(text("قهوة • عصائر • حلويات",19));
  button(col,"فتح المنيو • الطلبات • بطاقة الولاء",v->openMenu());
  col.addView(text("تنبيه القرب",24));col.addView(text("فعّل التنبيه لتصلك رسالة عند الاقتراب من المحل حتى بعد إغلاق التطبيق بشكل عادي. يُعالج موقعك على جهازك ولا نرسله للخادم.",16));
  status=text("",16);col.addView(status);enable=button(col,"تفعيل تنبيه القرب",v->consent());
  button(col,"إيقاف تنبيه القرب",v->disable());button(col,"اختبار الإشعار على جهازي",v->{if(!Nearby.notices(this)){requestNotice();return;}Nearby.notify(this,true);toast("تم طلب إشعار تجريبي؛ لا يعتمد على موقعك.");});
  button(col,"إعدادات الصلاحيات",v->settings());col.addView(text("الطرة – المثلث الرئيسي • نطاق تقريبي 150 مترًا • منع التكرار 6 ساعات",14));
  if(!handle(getIntent()) && b==null) col.post(()->openMenu());
 }
 @Override protected void onResume(){super.onResume();refresh();if(!busy&&Nearby.enabled(this)&&Nearby.foreground(this)&&Nearby.background(this)&&Nearby.notices(this)&&!Nearby.prefs(this).getBoolean("registered",false))activate();}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handle(i);}
 boolean handle(Intent i){
  if(i.getBooleanExtra("open_settings",false)){i.removeExtra("open_settings");return true;}
  if(i.getBooleanExtra("open_menu",false)){i.removeExtra("open_menu");openMenu();return true;}
  return false;
 }
 void openMenu(){
  try {
   Uri uri=Uri.parse(Nearby.MENU);
   Intent view=new Intent(Intent.ACTION_VIEW,uri).addCategory(Intent.CATEGORY_BROWSABLE);
   ResolveInfo resolved=getPackageManager().resolveActivity(view,0);
   String browser=resolved==null?null:resolved.activityInfo.packageName;
   if(browser==null||"android".equals(browser)) { Nearby.menu(this); return; }
   Intent service=new Intent("android.support.customtabs.action.CustomTabsService").setPackage(browser);
   if(getPackageManager().resolveService(service,0)==null){Nearby.menu(this);return;}
   Intent settingsIntent=new Intent(this,MainActivity.class).putExtra("open_settings",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
   PendingIntent settingsPending=PendingIntent.getActivity(this,3,settingsIntent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   CustomTabColorSchemeParams colors=new CustomTabColorSchemeParams.Builder().setToolbarColor(purple).build();
   CustomTabsIntent tab=new CustomTabsIntent.Builder().setDefaultColorSchemeParams(colors).setShowTitle(true).addMenuItem("إعدادات تنبيه القرب",settingsPending).build();
   tab.intent.setPackage(browser);
   tab.launchUrl(this,uri);
  } catch(Exception e){try{Nearby.menu(this);}catch(Exception ignored){toast("تعذر فتح المنيو. تحقق من وجود متصفح واتصال بالإنترنت.");}}
 }
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextColor(purple);t.setTextSize(size);t.setGravity(Gravity.CENTER);t.setPadding(0,dp(9),0,dp(9));return t;}
 Button button(LinearLayout c,String s,View.OnClickListener l){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setTextSize(16);android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(purple);bg.setCornerRadius(dp(16));b.setBackground(bg);b.setPadding(dp(12),dp(12),dp(12),dp(12));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(7),0,dp(7));c.addView(b,p);b.setOnClickListener(l);return b;}
 void refresh(){if(status==null)return;boolean permissions=Nearby.foreground(this)&&Nearby.background(this)&&Nearby.notices(this);boolean active=Nearby.enabled(this)&&permissions&&Nearby.prefs(this).getBoolean("registered",false);status.setText(active?"التنبيه مفعّل — يعتمد التوقيت على دقة الجهاز":Nearby.enabled(this)?"التنبيه يحتاج مراجعة الصلاحيات أو إعادة التفعيل":"التنبيه غير مفعّل");enable.setEnabled(!busy);}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 void consent(){new AlertDialog.Builder(this).setTitle("تنبيه اختياري عند الاقتراب").setMessage("يستخدم التطبيق الموقع الدقيق في الخلفية فقط لمعرفة دخول نطاق المحل وإرسال إشعار محلي. لا يُرسل موقعك إلى توت فريش. يمكنك إيقافه في أي وقت، واستخدام المنيو دون تفعيل التنبيه.").setPositiveButton("متابعة",(d,w)->permissions()).setNegativeButton("ليس الآن",null).show();}
 void requestNotice(){if(Build.VERSION.SDK_INT>=33&&!Nearby.has(this,Manifest.permission.POST_NOTIFICATIONS))requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},10);else settings();}
 void permissions(){if(!Nearby.notices(this)){requestNotice();return;}if(!Nearby.foreground(this)){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},11);return;}if(!Nearby.background(this)){new AlertDialog.Builder(this).setTitle("السماح بالموقع في الخلفية").setMessage("اختر الموقع ثم السماح طوال الوقت. بعد الرجوع اضغط تفعيل تنبيه القرب مرة أخرى.").setPositiveButton("متابعة",(d,w)->{if(Build.VERSION.SDK_INT==29)requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION},12);else settings();}).setNegativeButton("إلغاء",null).show();return;}activate();}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] grants){super.onRequestPermissionsResult(r,p,grants);refresh();if((r==11&&Nearby.foreground(this))||(r==12&&Nearby.background(this)))permissions();else if(r==10&&Nearby.notices(this))toast("تم السماح بالإشعارات. اضغط تفعيل تنبيه القرب للمتابعة.");}
 void settings(){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
 void activate(){if(busy||!Nearby.foreground(this)||!Nearby.background(this)||!Nearby.notices(this))return;busy=true;Nearby.prefs(this).edit().putBoolean("enabled",true).putBoolean("registered",false).apply();refresh();try{Nearby.register(this).addOnCompleteListener(t->{busy=false;Nearby.prefs(this).edit().putBoolean("registered",t.isSuccessful()).apply();refresh();if(!t.isSuccessful())toast("تعذر تفعيل النطاق؛ تحقق من خدمات Google والموقع.");});}catch(Exception e){busy=false;refresh();toast("تعذر تفعيل النطاق.");}}
 void disable(){if(busy)return;Nearby.prefs(this).edit().putBoolean("enabled",false).putBoolean("registered",false).apply();Nearby.remove(this);refresh();}
}
