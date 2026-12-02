package jo.tootfresh.nearby;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import com.google.android.gms.location.*;
import com.google.android.gms.tasks.Task;
final class Nearby {
 static final String MENU="https://toot-fresh-luxury-test.pages.dev/", ID="toot-fresh-150", CHANNEL="toot-nearby";

 static final float RADIUS=150f;
 static final long COOLDOWN=6*60*60*1000L;
 static final String TITLE="توت فريش قريب منك! 📍", BODY="قريب علينا؟ مرّ علينا وخذ قهوتك المفضلة ودلّل حالك بأشهى الحلويات. بنستناك!";
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("nearby",0);}
 static boolean has(Context c,String p){return c.checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
 static boolean foreground(Context c){return has(c,Manifest.permission.ACCESS_FINE_LOCATION);}
 static boolean background(Context c){return Build.VERSION.SDK_INT<29||has(c,Manifest.permission.ACCESS_BACKGROUND_LOCATION);}
 static boolean notices(Context c){return (Build.VERSION.SDK_INT<33||has(c,Manifest.permission.POST_NOTIFICATIONS))&&c.getSystemService(NotificationManager.class).areNotificationsEnabled();}
 static boolean enabled(Context c){return prefs(c).getBoolean("enabled",false);}
 static PendingIntent pending(Context c){return PendingIntent.getBroadcast(c,1,new Intent(c,FenceReceiver.class),PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));}
 static Task<Void> register(Context c){
  double lat,lon;try{lat=Double.parseDouble(prefs(c).getString("lat","NaN"));lon=Double.parseDouble(prefs(c).getString("lon","NaN"));}catch(Exception e){return com.google.android.gms.tasks.Tasks.forException(e);}
  if(!Double.isFinite(lat)||!Double.isFinite(lon)||Math.abs(lat)>90||Math.abs(lon)>180)return com.google.android.gms.tasks.Tasks.forException(new IllegalStateException("Shop location not configured"));
  Geofence f=new Geofence.Builder().setRequestId(ID).setCircularRegion(lat,lon,RADIUS).setExpirationDuration(Geofence.NEVER_EXPIRE).setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER).build();
  GeofencingRequest req=new GeofencingRequest.Builder().setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER).addGeofence(f).build();
  return LocationServices.getGeofencingClient(c).addGeofences(req,pending(c));
 }
 static Task<Void> remove(Context c){return LocationServices.getGeofencingClient(c).removeGeofences(pending(c));}
 static void channel(Context c){NotificationChannel ch=new NotificationChannel(CHANNEL,"تنبيه قرب توت فريش",NotificationManager.IMPORTANCE_HIGH);c.getSystemService(NotificationManager.class).createNotificationChannel(ch);}
 static void notify(Context c,boolean test){
  if(!notices(c))return; channel(c);
  NotificationManager nm=c.getSystemService(NotificationManager.class);if(nm.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE)return;
  long now=System.currentTimeMillis(),last=prefs(c).getLong("last",0);if(!test&&last<=now&&now-last<COOLDOWN)return;
  Intent launch=new Intent(c,MainActivity.class).putExtra("open_menu",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  PendingIntent pi=PendingIntent.getActivity(c,2,launch,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_notice).setContentTitle(TITLE+(test?" (اختبار)":"")).setContentText(BODY).setStyle(new Notification.BigTextStyle().bigText(BODY)).setContentIntent(pi).setAutoCancel(true).build();
  nm.notify(test?202:201,n);if(!test)prefs(c).edit().putLong("last",now).apply();
 }

}
