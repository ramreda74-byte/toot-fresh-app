package jo.tootfresh.nearby;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.webkit.*;
import android.view.*;
import android.widget.*;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import androidx.webkit.JavaScriptReplyProxy;
import org.json.JSONObject;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
 static final String ORIGIN="https://toot-fresh-luxury-test.pages.dev";
 static final String HOST="toot-fresh-luxury-test.pages.dev";
 final ExecutorService io=Executors.newSingleThreadExecutor();
 WebView web; JavaScriptReplyProxy reply; boolean requestingNear=false, allSetup=false, awaitingNoticeSettings=false, awaitingNearSettings=false;
 @Override public void onCreate(Bundle b){super.onCreate(b);
  getWindow().setStatusBarColor(0xff190e18);getWindow().setNavigationBarColor(0xff190e18);
  Nearby.channel(this);
  web=new WebView(this);web.setBackgroundColor(0xff190e18);
  if(Build.VERSION.SDK_INT>=35){web.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime());v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;});}
  setContentView(web);
  WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSupportMultipleWindows(false);s.setUserAgentString(s.getUserAgentString()+" TootFreshNative/22 TootFreshAll/28");s.setCacheMode(WebSettings.LOAD_DEFAULT);
  CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){if(!r.isForMainFrame())return false;return route(r.getUrl());}
   @Override public void onReceivedSslError(WebView v,SslErrorHandler h,android.net.http.SslError e){h.cancel();}
   @Override public void onPageFinished(WebView v,String u){if(allowed(Uri.parse(u)))v.evaluateJavascript("(function(){var d=document.getElementById('tfInstallDialog');if(d&&d.open)d.close();var x=document.getElementById('tfInstallShortcut');if(x)x.hidden=true;window.tfMobileInstallPending=false;})()",null);}
  });
  web.setWebChromeClient(new WebChromeClient());
  if(WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)){
   WebViewCompat.addWebMessageListener(web,"TootNative",Collections.singleton(ORIGIN),(v,message,source,mainFrame,proxy)->{
    if(!mainFrame||!ORIGIN.equals(source.toString())&&!((ORIGIN+"/").equals(source.toString())))return;
    try{JSONObject m=new JSONObject(message.getData());reply=proxy;String op=m.optString("op");
     switch(op){
      case "state":sendState();break;
      case "enablePush":enablePush();break;
      case "enableAll":enableAll();break;
      case "nearOn":enableNear();break;
      case "nearOff":allSetup=false;Nearby.prefs(this).edit().putBoolean("enabled",false).putBoolean("registered",false).apply();requestingNear=false;Nearby.remove(this);sendState();break;
      case "member":String token=m.optString("token","");if(token.matches("[A-Za-z0-9_-]{32,160}")){StoreApi.prefs(this).edit().putString("token",token).apply();if(PushBridge.wanted(this))OrderWorker.refresh(this);}sendState();break;
     }
    }catch(Exception ignored){}
   });
  }
  if(b==null)open(getIntent());else if(web.restoreState(b)==null)open(getIntent());
 }
 boolean allowed(Uri u){String path=u.getPath();return "https".equals(u.getScheme())&&HOST.equalsIgnoreCase(u.getHost())&&(u.getPort()==-1||u.getPort()==443)&&(path==null||path.isEmpty()||path.equals("/")||path.equals("/index.html"));}
 boolean route(Uri u){if(allowed(u))return false;String scheme=u.getScheme();if("https".equals(scheme)||"tel".equals(scheme)||"mailto".equals(scheme)||"geo".equals(scheme)){try{startActivity(new Intent("tel".equals(scheme)?Intent.ACTION_DIAL:Intent.ACTION_VIEW,u));}catch(ActivityNotFoundException ignored){Toast.makeText(this,"لا يوجد تطبيق لفتح الرابط",Toast.LENGTH_SHORT).show();}}return true;}
 void open(Intent i){web.loadUrl(ORIGIN+"/?app=android22"+(i!=null&&i.getBooleanExtra("open_orders",false)?"#tf-order-tracker":""));}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);open(i);}
 @Override protected void onSaveInstanceState(Bundle b){web.saveState(b);super.onSaveInstanceState(b);}
 @Override protected void onResume(){super.onResume();if(TootApplication.ready)PushBridge.apply(this);if(awaitingNoticeSettings){awaitingNoticeSettings=false;if(Nearby.notices(this))activatePush();else{allSetup=false;sendState();}}if(awaitingNearSettings){awaitingNearSettings=false;if(requestingNear&&Nearby.foreground(this)&&Nearby.background(this))registerNear();else requestingNear=false;}else if(requestingNear&&Nearby.foreground(this)&&Nearby.background(this))registerNear();sendState();}
 @Override public void onBackPressed(){if(web.canGoBack())web.goBack();else super.onBackPressed();}
 void sendState(){if(reply==null)return;try{JSONObject state=new JSONObject();state.put("allSupported",true);state.put("allSetup",allSetup||requestingNear);state.put("orderNotices",StoreApi.prefs(this).getBoolean("order_notices",false));state.put("pushReady",TootApplication.ready);state.put("pushId",TootApplication.ready?PushBridge.id(this):"");state.put("notifications",Nearby.notices(this));state.put("nearby",Nearby.enabled(this)&&Nearby.foreground(this)&&Nearby.background(this)&&Nearby.prefs(this).getBoolean("registered",false));reply.postMessage(state.toString());}catch(Exception ignored){}}
 void enableAll(){if(allSetup||requestingNear)return;allSetup=true;if(Nearby.notices(this)){activatePush();return;}if(Build.VERSION.SDK_INT>=33&&!Nearby.has(this,Manifest.permission.POST_NOTIFICATIONS)){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},10);return;}awaitingNoticeSettings=true;startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));}
 void enablePush(){new AlertDialog.Builder(this).setTitle("إشعارات توت فريش").setMessage("اسمح بالإشعارات لتصلك تحديثات الطلبات. يمكنك إيقافها من إعدادات الهاتف.").setPositiveButton("تفعيل",(d,w)->{if(Build.VERSION.SDK_INT>=33&&!Nearby.has(this,Manifest.permission.POST_NOTIFICATIONS)){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},10);}else if(!Nearby.notices(this)){startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));}else activatePush();}).setNegativeButton("ليس الآن",null).show();}
 void activatePush(){if(!Nearby.notices(this)){allSetup=false;sendState();return;}OrderWorker.schedule(this,true);if(TootApplication.ready){PushBridge.apply(this);OrderWorker.refresh(this);}if(allSetup){allSetup=false;if(!(Nearby.enabled(this)&&Nearby.foreground(this)&&Nearby.background(this)&&Nearby.prefs(this).getBoolean("registered",false))){requestingNear=true;nearPermissions();}}sendState();}
 void enableNear(){new AlertDialog.Builder(this).setTitle("تنبيه الاقتراب من توت فريش").setMessage("اختياري: يستخدم التطبيق الموقع الدقيق في الخلفية لتنبيهك ضمن 150 مترًا من المحل. لا نرسل موقعك إلى الخادم. تستطيع إيقافه في أي وقت.").setPositiveButton("متابعة",(d,w)->{requestingNear=true;nearPermissions();}).setNegativeButton("ليس الآن",(d,w)->sendState()).show();}
 void nearPermissions(){if(!Nearby.notices(this)){if(Build.VERSION.SDK_INT>=33&&!Nearby.has(this,Manifest.permission.POST_NOTIFICATIONS)){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},11);}else{requestingNear=false;Toast.makeText(this,"فعّل إشعارات الهاتف أولًا",Toast.LENGTH_LONG).show();sendState();}return;}if(!Nearby.foreground(this)){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},12);return;}if(!Nearby.background(this)){if(Build.VERSION.SDK_INT==29){requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION},13);}else{new AlertDialog.Builder(this).setTitle("السماح بالموقع طوال الوقت").setMessage("من أذونات التطبيق، افتح الموقع واختر السماح طوال الوقت.").setPositiveButton("الإعدادات",(d,w)->{awaitingNearSettings=true;startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}).setNegativeButton("إلغاء",(d,w)->{requestingNear=false;sendState();}).setOnCancelListener(d->{requestingNear=false;sendState();}).show();}return;}registerNear();}
 void registerNear(){if(!requestingNear)return;requestingNear=false;io.execute(()->{try{JSONObject c=StoreApi.request("nearby-config","",null);double lat=c.optDouble("latitude",Double.NaN),lon=c.optDouble("longitude",Double.NaN);if(!c.optBoolean("configured")||!Double.isFinite(lat)||!Double.isFinite(lon)||Math.abs(lat)>90||Math.abs(lon)>180)throw new IllegalStateException("موقع المحل غير مهيأ");runOnUiThread(()->{if(isFinishing()||isDestroyed()||!Nearby.foreground(this)||!Nearby.background(this))return;Nearby.prefs(this).edit().putString("lat",Double.toString(lat)).putString("lon",Double.toString(lon)).putBoolean("enabled",true).apply();Nearby.register(this).addOnCompleteListener(t->{Nearby.prefs(this).edit().putBoolean("registered",t.isSuccessful()).putBoolean("enabled",t.isSuccessful()).apply();Toast.makeText(this,t.isSuccessful()?"تم تفعيل الاقتراب":"تعذر تفعيل الاقتراب",Toast.LENGTH_LONG).show();sendState();});});}catch(Exception e){runOnUiThread(()->{Toast.makeText(this,"موقع المحل غير جاهز",Toast.LENGTH_LONG).show();sendState();});}});}
 @Override public void onRequestPermissionsResult(int code,String[] p,int[] result){super.onRequestPermissionsResult(code,p,result);if(code==10){activatePush();return;}if(code==11&&Nearby.notices(this)||code==12&&Nearby.foreground(this)||code==13&&Nearby.background(this)){nearPermissions();return;}requestingNear=false;sendState();}
 @Override protected void onDestroy(){reply=null;io.shutdownNow();if(web!=null)web.destroy();super.onDestroy();}
}
