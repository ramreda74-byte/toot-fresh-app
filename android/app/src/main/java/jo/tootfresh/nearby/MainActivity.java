package jo.tootfresh.nearby;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import android.util.Base64;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;
public class MainActivity extends Activity{
 static final int PURPLE=0xff671b53,INK=0xff302337,PALE=0xfffff6fa,WHITE=0xffffffff,ROSE=0xffa64c83;
 final ExecutorService io=Executors.newSingleThreadExecutor();final Handler h=new Handler(Looper.getMainLooper());
 LinearLayout root,body,nav;ScrollView scroll;TextView banner;Button noticeButton;int tab=0;boolean foreground=false,syncing=false,sending=false,activating=false;
 StoreApi.Catalog catalog; JSONObject me=new JSONObject(),fees; String error="",filter="",area="pickup",reqId=null;long offset=0;
 final ArrayList<Line> cart=new ArrayList<>();EditText name,phone,address;String nameValue="",phoneValue="",addressValue="";boolean saveProfile=false,cartRestored=false;
 final ArrayList<TextView> countdowns=new ArrayList<>();
 String welcome=""; long welcomeVisit=0;
 void updateWelcome(){long now=System.currentTimeMillis(); android.content.SharedPreferences p=StoreApi.prefs(this); long last=p.getLong("welcome_last_visit",0); if(welcome.isEmpty()||now-welcomeVisit>=86400000L){welcome=last==0?"أهلاً وسهلاً فيك بعيلة توت فريش، نورتنا!":now-last>=172800000L?"اشتقنالك! توت فريش بانتظارك، ومزاجك علينا.":"نورتنا من جديد، دايماً بنسعد بشوفتك.";welcomeVisit=now;}p.edit().putLong("welcome_last_visit",now).apply();}
 static class Line{StoreApi.Product p;int variant,qty=1;Line(StoreApi.Product p,int v){this.p=p;variant=v;}String price(){return p.prices.get(variant);}String label(){String l=p.labels.get(variant);return p.name+(l.isEmpty()?"":" — "+l);}}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(PURPLE);getWindow().setNavigationBarColor(PURPLE);Nearby.channel(this);PushBridge.apply(this);loadProfile();updateWelcome();buildShell();handle(getIntent());render();loadCatalog();sync();h.post(tick);}
 void loadProfile(){SharedPreferences p=StoreApi.prefs(this);saveProfile=p.getBoolean("save_profile",false);if(saveProfile){nameValue=p.getString("name","");phoneValue=p.getString("phone","");addressValue=p.getString("address","");}}
 void buildShell(){root=new LinearLayout(this);root.setOrientation(1);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);root.setBackgroundColor(PALE);setContentView(root);
  if(Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((v,in)->{android.graphics.Insets a=in.getInsets(WindowInsets.Type.systemBars());v.setPadding(a.left,a.top,a.right,a.bottom);return in;});
  LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(16),dp(12),dp(16),dp(12));header.setBackgroundColor(PURPLE);
  ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_launcher);header.addView(logo,new LinearLayout.LayoutParams(dp(48),dp(48)));
  TextView title=text("TOOT FRESH\nتوت فريش دايمًا معك",18,WHITE,true);title.setPadding(dp(12),0,dp(12),0);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));root.addView(header);
  noticeButton=button(root,"تفعيل جميع الإشعارات",v->{if(!PushBridge.wanted(this))showPermissionChoice();else notificationOptions();});updateNoticeButton();
  banner=text("",13,INK,false);banner.setPadding(dp(16),dp(5),dp(16),dp(5));root.addView(banner);
  scroll=new ScrollView(this);scroll.setFillViewport(true);body=new LinearLayout(this);body.setOrientation(1);body.setPadding(dp(14),dp(10),dp(14),dp(24));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER);nav.setBackgroundColor(WHITE);nav.setPadding(dp(3),dp(5),dp(3),dp(6));root.addView(nav);
 }
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.START);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
 GradientDrawable bg(int color,int rad){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(rad));return g;}
 void heading(LinearLayout l,String s){TextView t=text(s,23,PURPLE,true);t.setPadding(0,dp(12),0,dp(10));l.addView(t);}
 void paragraph(LinearLayout l,String s){TextView t=text(s,15,INK,false);t.setPadding(0,dp(6),0,dp(6));l.addView(t);}
 LinearLayout card(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setBackground(bg(WHITE,16));l.setPadding(dp(14),dp(12),dp(14),dp(12));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,0,0,dp(10));body.addView(l,p);return l;}
 Button button(LinearLayout l,String title,View.OnClickListener f){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(WHITE);b.setTextSize(15);b.setBackground(bg(PURPLE,12));b.setPadding(dp(12),dp(8),dp(12),dp(8));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(6),0,dp(6));l.addView(b,p);b.setOnClickListener(f);return b;}
 void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 void capture(){if(tab==1&&name!=null){nameValue=name.getText().toString();phoneValue=phone.getText().toString();addressValue=address.getText().toString();}}
 void go(int t){capture();tab=t;render();scroll.scrollTo(0,0);}
 void updateNav(){nav.removeAllViews();String[] titles={"المنيو","السلة ("+cart.stream().mapToInt(x->x.qty).sum()+")","طلباتي","حسابي"};for(int i=0;i<4;i++){final int k=i;TextView t=text(titles[i],13,i==tab?WHITE:PURPLE,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(3),dp(13),dp(3),dp(13));t.setBackground(bg(i==tab?PURPLE:WHITE,10));nav.addView(t,new LinearLayout.LayoutParams(0,-2,1));t.setOnClickListener(v->go(k));}}
 void updateBanner(){banner.setText(error.isEmpty()?(fees==null?"جارٍ الاتصال بالمحل…":"متصل بنظام توت فريش • "+me.optInt("stars")+" / 5 نجوم"):error);banner.setTextColor(error.isEmpty()?INK:0xffb00020);}
 void render(){if(root==null)return;capture();body.removeAllViews();countdowns.clear();name=null;updateBanner();updateNoticeButton();updateNav();if(tab==0)menu();else if(tab==1)basket();else if(tab==2)orders();else account();}
 void handle(Intent i){if(i==null)return;if(i.getBooleanExtra("open_orders",false)){i.removeExtra("open_orders");go(2);}else if(i.getBooleanExtra("open_menu",false)){i.removeExtra("open_menu");go(0);}}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handle(i);}
 @Override protected void onResume(){super.onResume();foreground=true;String oldWelcome=welcome;updateWelcome();if(tab==0&&!oldWelcome.equals(welcome))render();PushBridge.apply(this);sync();updateNoticeButton();if(tab==3)render();if(!resumePermissionSetup())h.post(this::showWelcomeNotice);}
 @Override protected void onPause(){foreground=false;capture();saveCart();super.onPause();}
 @Override protected void onDestroy(){h.removeCallbacksAndMessages(null);io.shutdownNow();super.onDestroy();}
 long lastSync=0;final Runnable tick=new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;for(TextView t:countdowns){long eta=(Long)t.getTag();long seconds=Math.max(0,(eta-System.currentTimeMillis()-offset+999)/1000);t.setText(seconds==0?"انتهى الوقت المتوقع — راجع حالة التجهيز":String.format(Locale.US,"المتبقي %02d:%02d",seconds/60,seconds%60));}if(foreground&&System.currentTimeMillis()-lastSync>=5000){lastSync=System.currentTimeMillis();PushBridge.retryIfNeeded(MainActivity.this);updateNoticeButton();sync();}h.postDelayed(this,1000);}};
 void loadCatalog(){io.execute(()->{try{StoreApi.Catalog cached=StoreApi.cachedCatalog(this);runOnUiThread(()->{if(isDestroyed()||catalog!=null)return;catalog=cached;restoreCart();if(tab==0||tab==1)render();});}catch(Exception ignored){}try{StoreApi.Catalog c=StoreApi.catalog(this);runOnUiThread(()->{if(isDestroyed())return;catalog=c;restoreCart();if(tab==0||tab==1)render();});}catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;error=catalog==null?"تعذر تحميل المنيو — تحقق من الإنترنت":"المنيو محفوظ على الجهاز — اتصل بالإنترنت لإتمام الطلب";updateBanner();if(tab==0)render();});}});}
 void saveCart(){if(!cartRestored)return;try{JSONArray a=new JSONArray();for(Line l:cart)a.put(StoreApi.obj("id",l.p.id,"name",l.p.name,"group",l.p.group,"price",l.price(),"label",l.p.labels.get(l.variant),"qty",l.qty));StoreApi.prefs(this).edit().putString("saved_cart",a.toString()).putString("saved_cart_request",reqId==null?"":reqId).apply();}catch(Exception e){android.util.Log.w("TOOT-CART","Cart save failed",e);}}
 void restoreCart(){if(cartRestored)return;cartRestored=true;try{JSONArray a=new JSONArray(StoreApi.prefs(this).getString("saved_cart","[]"));for(int i=0;i<a.length()&&i<50;i++){JSONObject j=a.getJSONObject(i);String price=j.getString("price");if(!price.matches("[0-9]+(\\.[0-9]+)?"))continue;StoreApi.Product p=new StoreApi.Product(j.getString("id"),j.getString("name"),j.optString("group"));p.prices.add(price);p.labels.add(j.optString("label"));Line l=new Line(p,0);l.qty=Math.max(1,Math.min(20,j.optInt("qty",1)));cart.add(l);}String saved=StoreApi.prefs(this).getString("saved_cart_request","");reqId=saved.isEmpty()?null:saved;}catch(Exception e){android.util.Log.w("TOOT-CART","Cart restore failed",e);}}
 void sync(){if(syncing||sending||isDestroyed())return;syncing=true;io.execute(()->{try{String token=StoreApi.member(this);PushBridge.sync(this,token);JSONObject m=StoreApi.request("me",token,null),f=StoreApi.request("delivery",token,null);OrderWorker.check(this,m);runOnUiThread(()->{syncing=false;if(isDestroyed())return;String prior=memberState(me);String oldFees=fees==null?"":fees.toString();me=m;fees=f;offset=m.optLong("server_now",System.currentTimeMillis())-System.currentTimeMillis();error="";updateBanner();if(tab==2&&!prior.equals(memberState(m))||tab==3&&!prior.equals(memberState(m))||tab==1&&(!oldFees.equals(f.toString())||!prior.equals(memberState(m)))&&name!=null&&!name.hasFocus()&&!phone.hasFocus()&&!address.hasFocus())render();});}catch(Exception e){runOnUiThread(()->{syncing=false;error="الاتصال: "+e.getMessage();updateBanner();});}});}
 String memberState(JSONObject m){return m.optInt("stars")+"|"+m.optString("id")+"|"+m.optString("orders");}
 void menu(){heading(body,"أهلاً بك في توت فريش");paragraph(body,(saveProfile&&!nameValue.trim().isEmpty()?nameValue.trim()+"، ":"")+welcome);paragraph(body,"شكراً لاختيارك توت فريش");paragraph(body,"اختار اللي بتحبه، واطلبه مباشرة من التطبيق.");
  if(catalog==null){paragraph(body,"جارٍ تحميل قائمة المنتجات…");button(body,"إعادة المحاولة",v->loadCatalog());return;}
  if(!catalog.photos.isEmpty())gallery();
  EditText search=new EditText(this);search.setSingleLine(true);search.setHint("ابحث عن صنف…");search.setText(filter);body.addView(search);
  LinearLayout list=new LinearLayout(this);list.setOrientation(1);body.addView(list);drawProducts(list);
  search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){filter=s.toString();drawProducts(list);}public void afterTextChanged(Editable e){}});
 }
 void gallery(){HorizontalScrollView hs=new HorizontalScrollView(this);LinearLayout row=new LinearLayout(this);hs.addView(row);body.addView(hs);int limit=Math.min(8,catalog.photos.size());for(int i=0;i<limit;i++){String[] photo=catalog.photos.get(i);LinearLayout item=new LinearLayout(this);item.setOrientation(1);item.setPadding(dp(3),dp(3),dp(3),dp(8));ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);item.addView(image,new LinearLayout.LayoutParams(dp(145),dp(105)));TextView label=text(photo[0],12,INK,true);label.setMaxLines(2);item.addView(label,new LinearLayout.LayoutParams(dp(145),-2));row.addView(item);io.execute(()->{try{byte[] raw=Base64.decode(photo[1].substring(photo[1].indexOf(',')+1),Base64.DEFAULT);BitmapFactory.Options o=new BitmapFactory.Options();o.inSampleSize=2;Bitmap bitmap=BitmapFactory.decodeByteArray(raw,0,raw.length,o);runOnUiThread(()->image.setImageBitmap(bitmap));}catch(Exception ignored){}});}}
 String expandedGroup="";
 void drawProducts(LinearLayout list){list.removeAllViews();LinkedHashMap<String,ArrayList<StoreApi.Product>> groups=new LinkedHashMap<>();for(StoreApi.Product p:catalog.products){if(!filter.isEmpty()&&!p.name.toLowerCase(Locale.ROOT).contains(filter.toLowerCase(Locale.ROOT)))continue;groups.computeIfAbsent(p.group,k->new ArrayList<>()).add(p);}
 for(Map.Entry<String,ArrayList<StoreApi.Product>> entry:groups.entrySet()){String group=entry.getKey();boolean expanded=!filter.isEmpty()||group.equals(expandedGroup);Button section=button(list,group+(expanded?"  ▴":"  ▾"),v->{if(!filter.isEmpty())return;expandedGroup=group.equals(expandedGroup)?"":group;drawProducts(list);});section.setContentDescription(group+(expanded?" — مفتوح":" — مغلق"));if(!expanded)continue;for(StoreApi.Product p:entry.getValue()){
  LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setBackground(bg(WHITE,12));row.setPadding(dp(10),dp(4),dp(10),dp(4));LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.setMargins(0,0,0,dp(6));list.addView(row,params);
  TextView t=text(p.name+"\n"+StoreApi.money(StoreApi.fils(p.prices.get(0)))+(p.prices.size()>1?" • أحجام":"") ,15,INK,true);row.addView(t,new LinearLayout.LayoutParams(0,-2,1));Button add=new Button(this);add.setText("+");add.setTextColor(WHITE);add.setBackground(bg(PURPLE,10));row.addView(add,new LinearLayout.LayoutParams(dp(48),dp(44)));add.setContentDescription("إضافة "+p.name);add.setOnClickListener(v->choose(p));}}}
 void choose(StoreApi.Product p){if(p.prices.size()==1){add(p,0);return;}String[] labels=new String[p.prices.size()];for(int i=0;i<labels.length;i++)labels[i]=(p.labels.get(i).isEmpty()?"":p.labels.get(i)+" — ")+StoreApi.money(StoreApi.fils(p.prices.get(i)));new AlertDialog.Builder(this).setTitle(p.name).setItems(labels,(d,w)->add(p,w)).show();}
 void add(StoreApi.Product p,int v){if(sending)return;for(Line x:cart)if(x.p.id.equals(p.id)&&x.price().equals(p.prices.get(v))){if(x.qty<20)x.qty++;reqId=null;saveCart();updateNav();message("تمت الإضافة للسلة");return;}if(cart.size()>=50){message("السلة ممتلئة");return;}cart.add(new Line(p,v));reqId=null;saveCart();updateNav();message("تمت الإضافة للسلة");}
 long gross(){long n=0;for(Line l:cart)n+=(long)StoreApi.fils(l.price())*l.qty;return n;}
 long subtotal(){return me.optInt("stars")==5?0:gross();}
 JSONObject areaData(){JSONObject a=fees==null?null:fees.optJSONObject("areas");return a==null?null:a.optJSONObject(area);}
 EditText field(LinearLayout l,String hint,String value,int type){EditText e=new EditText(this);e.setHint(hint);e.setText(value);e.setInputType(type);e.setTextSize(16);e.setSingleLine(true);l.addView(e);e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){reqId=null;}public void afterTextChanged(Editable x){}});return e;}
 void basket(){heading(body,"سلة المشتريات");if(cart.isEmpty()){paragraph(body,"السلة فارغة.");button(body,"تصفح المنيو",v->go(0));return;}for(Line x:new ArrayList<>(cart)){LinearLayout c=card();paragraph(c,x.qty+" × "+x.label()+" — "+StoreApi.money((long)StoreApi.fils(x.price())*x.qty));LinearLayout controls=new LinearLayout(this);c.addView(controls);String[] labels={"زيادة","ناقص","حذف"};for(int i=0;i<3;i++){final int k=i;Button b=new Button(this);b.setText(labels[i]);b.setEnabled(!sending);controls.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnClickListener(v->{capture();if(k==0&&x.qty<20)x.qty++;if(k==1&&--x.qty==0||k==2)cart.remove(x);reqId=null;saveCart();render();});}}
  LinearLayout c=card();heading(c,"بيانات الطلب");name=field(c,"اسم الزبون",nameValue,1);phone=field(c,"رقم الهاتف",phoneValue,3);address=field(c,"العنوان وأقرب معلم",addressValue,1);c.removeView(address);address.setVisibility(area.equals("pickup")?View.GONE:View.VISIBLE);
  CheckBox save=new CheckBox(this);save.setText("حفظ بياناتي على هذا الجهاز");save.setChecked(saveProfile);save.setOnCheckedChangeListener((v,b)->{saveProfile=b;if(!b)StoreApi.prefs(this).edit().remove("name").remove("phone").remove("address").putBoolean("save_profile",false).apply();});
  JSONObject all=fees==null?null:fees.optJSONObject("areas");ArrayList<String> keys=new ArrayList<>(),labels=new ArrayList<>();if(all!=null){Iterator<String> it=all.keys();while(it.hasNext()){String k=it.next();JSONObject a=all.optJSONObject(k);if(a!=null&&a.optBoolean("enabled")&&(k.equals("pickup")||fees.optBoolean("enabled"))){keys.add(k);labels.add(a.optString("name")+" • "+StoreApi.money(a.optLong("fee")));}}}
  if(!keys.contains(area)&&!keys.isEmpty())area=keys.get(0);address.setVisibility(area.equals("pickup")?View.GONE:View.VISIBLE);heading(c,"طريقة الاستلام / منطقة التوصيل");if(!keys.isEmpty()){Spinner sp=new Spinner(this);sp.setContentDescription("طريقة الاستلام / منطقة التوصيل");sp.setMinimumHeight(dp(48));ArrayAdapter<String> ad=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels);sp.setAdapter(ad);sp.setSelection(keys.indexOf(area));c.addView(sp);sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> x){}public void onItemSelected(AdapterView<?> a,View v,int p,long id){if(!keys.get(p).equals(area)){capture();area=keys.get(p);reqId=null;render();}}});}
  c.addView(address);c.addView(save);
  JSONObject d=areaData();long fee=d==null?0:d.optLong("fee");paragraph(c,"قيمة الأصناف: "+StoreApi.money(gross())+"\nخصم الولاء: "+StoreApi.money(gross()-subtotal())+"\nالتوصيل: "+StoreApi.money(fee));heading(c,"الإجمالي "+StoreApi.money(subtotal()+fee));Button send=button(c,sending?"جارٍ إرسال الطلب…":"إرسال الطلب للمحل",v->send());send.setEnabled(!sending&&d!=null&&!pendingOrder());if(pendingOrder())paragraph(c,"يوجد طلب معلق بانتظار موافقة المحل.");name.setEnabled(!sending);phone.setEnabled(!sending);address.setEnabled(!sending);}
 boolean pendingOrder(){JSONArray a=me.optJSONArray("orders");if(a!=null)for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&o.optString("status").equals("pending"))return true;}return false;}
 void send(){if(sending||cart.isEmpty()||areaData()==null)return;capture();if(!PushBridge.wanted(this)){new AlertDialog.Builder(this).setTitle("تفعيل الإشعارات").setMessage("يلزم تفعيل إشعارات الطلبات قبل إرسال الطلب.").setPositiveButton("تفعيل",(d,w)->beginAllNotices()).setNegativeButton("إلغاء",null).show();return;}String n=nameValue.trim(),p=phoneValue.trim().replaceAll("[\\s()\\-]",""),a=addressValue.trim();if(n.length()<2||!p.matches("(07[0-9]{8}|\\+9627[0-9]{8}|009627[0-9]{8})")||!area.equals("pickup")&&a.length()<5){message("أدخل الاسم والهاتف الأردني والعنوان عند التوصيل");return;}try{
  if(reqId==null)reqId=UUID.randomUUID().toString();saveCart();JSONArray items=new JSONArray();for(Line x:cart)items.put(StoreApi.obj("product",x.p.id,"price",x.price(),"qty",x.qty));
  JSONObject data=StoreApi.obj("id",reqId,"items",items,"customer_name",n,"phone",p,"address",a,"area",area,"quoted_fee",areaData().optLong("fee"),"quoted_subtotal",subtotal(),"push_id",PushBridge.orderID(this));
  sending=true;render();io.execute(()->{try{String token=StoreApi.member(this);PushBridge.sync(this,token);String pushId=PushBridge.id(this);for(int attempt=0;pushId.isEmpty()&&PushBridge.wanted(this)&&attempt<12;attempt++){if(attempt%6==0)runOnUiThread(()->PushBridge.apply(this));Thread.sleep(500);pushId=PushBridge.id(this);}if(!PushBridge.wanted(this))throw new IllegalStateException("يجب تفعيل إشعارات الطلبات قبل إرسال الطلب.");final boolean pushAvailable=!pushId.isEmpty();data.put("push_id",pushAvailable?pushId:JSONObject.NULL);StoreApi.request("order",token,data);try{ReminderWorker.onOrder(this);}catch(Exception e){android.util.Log.w("TOOT-REMINDER","Reminder reset failed",e);}StoreApi.prefs(this).edit().putString("orderstate-"+data.optString("id"),"pending/").apply();if(saveProfile)StoreApi.prefs(this).edit().putBoolean("save_profile",true).putString("name",n).putString("phone",p).putString("address",a).apply();try{JSONObject updated=StoreApi.request("me",token,null);OrderWorker.check(this,updated);}catch(Exception ignored){}runOnUiThread(()->{sending=false;cart.clear();reqId=null;saveCart();message("تم إرسال الطلب");go(2);sync();if(!pushAvailable&&!isFinishing()&&!isDestroyed())new AlertDialog.Builder(this).setTitle("تم إرسال طلبك").setMessage("إشعارات الهاتف مفعّلة، لكن خدمة الإشعارات الفورية لم تسجل الجهاز بعد. تابع الوقت وحالة طلبك من طلباتي؛ سنحدّث الحالة تلقائيًا أثناء فتح التطبيق، وقد تتأخر التنبيهات عند إغلاقه.").setPositiveButton("موافق",null).show();});}catch(Exception e){runOnUiThread(()->{sending=false;message(e.getMessage());render();sync();});}});
 }catch(Exception e){message("تعذر إعداد الطلب");}}
 void orders(){heading(body,"متابعة طلباتي");button(body,"تحديث الحالة",v->sync());JSONArray arr=me.optJSONArray("orders");if(arr==null||arr.length()==0){paragraph(body,"لا توجد طلبات حتى الآن.");return;}for(int i=0;i<arr.length();i++){JSONObject o=arr.optJSONObject(i);if(o==null)continue;LinearLayout c=card();heading(c,StoreApi.status(o));String id=o.optString("id");paragraph(c,"طلب #"+id.substring(0,Math.min(8,id.length()))+" • "+StoreApi.money(StoreApi.orderTotal(o)));JSONArray items=o.optJSONArray("items");if(items==null)try{items=new JSONArray(o.optString("items","[]"));}catch(Exception ignored){}if(items!=null)for(int j=0;j<items.length();j++){JSONObject item=items.optJSONObject(j);if(item!=null){String line=item.optInt("qty")+" × "+item.optString("name");Object price=item.opt("price");if(price!=null&&price!=JSONObject.NULL)try{line+=" • سعر القطعة: "+StoreApi.money(StoreApi.fils(price.toString()));}catch(Exception ignored){}paragraph(c,line);}}JSONObject d=o.optJSONObject("details");if(d!=null){paragraph(c,d.optString("area_name"));String destination=d.optString("address",o.optString("address",""));if(!destination.isEmpty())paragraph(c,"العنوان: "+destination);long delivery=d.optLong("delivery_fee",0);if(d.has("delivery_fee")){paragraph(c,"الأصناف بعد الخصم: "+StoreApi.money(StoreApi.orderTotal(o)-delivery));paragraph(c,"التوصيل: "+StoreApi.money(delivery));}paragraph(c,"الإجمالي: "+StoreApi.money(StoreApi.orderTotal(o)));if(o.optString("status").equals("approved")&&d.optString("stage").equals("preparing")&&d.optLong("eta_at")>0){TextView timer=text("",24,PURPLE,true);timer.setTag(d.optLong("eta_at"));c.addView(timer);countdowns.add(timer);}}}}
 void openReview(){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://search.google.com/local/writereview?placeid=ChIJ09eOTQD1GxURxpyX5MRzoUA")));}catch(ActivityNotFoundException e){message("تعذر فتح صفحة تقييم Google");}}
 void reviewCard(){LinearLayout r=card();heading(r,"رأيك يهمنا");paragraph(r,"شاركنا تجربتك مع توت فريش");LinearLayout stars=new LinearLayout(this);stars.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);stars.setGravity(Gravity.CENTER);r.addView(stars);for(int k=1;k<=5;k++){TextView star=text("★",32,0xffd49b12,true);star.setGravity(Gravity.CENTER);star.setMinHeight(dp(48));star.setContentDescription("فتح تقييم Google — "+k+" نجوم");star.setClickable(true);star.setFocusable(true);stars.addView(star,new LinearLayout.LayoutParams(0,-2,1));star.setOnClickListener(v->openReview());}button(r,"قيّمنا على Google",v->openReview());}
 void account(){heading(body,"حسابي وبطاقة الولاء");reviewCard();LinearLayout c=card();int stars=me.optInt("stars");StringBuilder marks=new StringBuilder();for(int i=0;i<5;i++)marks.append(i<stars?"★":"☆");heading(c,marks.toString());paragraph(c,stars+" / 5 نجوم — "+(stars==5?"طلب المكافأة التالي وفق نظام المحل":"كل طلب مؤكد يضيف نجمة"));paragraph(c,"عضوية "+me.optString("id","—"));LinearLayout pushCard=card();heading(pushCard,"حالة إشعارات الطلبات");paragraph(pushCard,PushBridge.status(this));button(pushCard,"إعادة محاولة التسجيل",v->{PushBridge.apply(this);OrderWorker.refresh(this);message("جارٍ إعادة محاولة التسجيل");h.postDelayed(()->{if(!isFinishing()&&!isDestroyed()&&tab==3)render();},4000);});paragraph(body,"الإصدار 2.1.10 — تجريبي. الحساب والطلب مرتبطان بخادم توت فريش.");}

 void updateNoticeButton(){
  if(noticeButton==null)return;
  boolean order=PushBridge.wanted(this),near=Nearby.enabled(this)&&Nearby.foreground(this)&&Nearby.background(this)&&Nearby.prefs(this).getBoolean("registered",false);
  boolean marketing=StoreApi.prefs(this).getBoolean("marketing_notices",false);
  noticeButton.setText(!order?"تفعيل جميع الإشعارات":near&&marketing&&!PushBridge.id(this).isEmpty()?"الإشعارات مفعّلة — إدارة":"استكمال تفعيل الإشعارات");
 }
 void showWelcomeNotice(){
  if(!foreground||isFinishing()||isDestroyed())return;
  SharedPreferences prefs=StoreApi.prefs(this);
  if(prefs.getBoolean("unified_notice_intro_v1",false))return;
  prefs.edit().putBoolean("unified_notice_intro_v1",true).apply();
  if(PushBridge.wanted(this)&&Nearby.enabled(this)&&Nearby.foreground(this)&&Nearby.background(this)&&Nearby.prefs(this).getBoolean("registered",false)&&prefs.getBoolean("marketing_notices",false))return;
  showPermissionChoice();
 }
 void showPermissionChoice(){
  new AlertDialog.Builder(this).setTitle("توت فريش دايمًا معك")
   .setMessage("فعّل إشعارات الطلبات والعروض والتذكير. ولتنبيه القرب ضمن 150 مترًا، اسمح بالموقع الدقيق طوال الوقت. لا نرسل موقعك للخادم، وتنبيه القرب اختياري.")
   .setPositiveButton("تفعيل كل الإشعارات",(d,w)->beginAllNotices())
   .setNegativeButton("ليس الآن",null).show();
 }
 void beginAllNotices(){if(Nearby.notices(this))enableAllNotices();else requestNotification(15,"all");}
 void notificationOptions(){
  String status=PushBridge.status(this)+"\n"+(Nearby.enabled(this)&&Nearby.foreground(this)&&Nearby.background(this)&&Nearby.prefs(this).getBoolean("registered",false)?"تنبيه الاقتراب مفعّل":"تنبيه الاقتراب غير مفعّل");
  new AlertDialog.Builder(this).setTitle("إشعارات توت فريش").setMessage("اختر إشعارات الطلبات فقط أو جميع التنبيهات، بما فيها تذكير كل يومين والموقع الدقيق بالخلفية ضمن 150 مترًا. لا نرسل موقعك للخادم.\n\n"+status)
   .setPositiveButton("تفعيل كل الإشعارات",(d,w)->beginAllNotices())
   .setNeutralButton("الطلبات فقط",(d,w)->{disableMarketing();enableOrderNotices();})
   .setNegativeButton("إيقاف الكل",(d,w)->{disableMarketing();setOrderNotices(false);}).show();
 }
 void enableAllNotices(){setOrderNotices(true);ReminderWorker.schedule(this,true);permissions();updateNoticeButton();}
 void disableMarketing(){ReminderWorker.schedule(this,false);Nearby.prefs(this).edit().putBoolean("enabled",false).putBoolean("registered",false).apply();Nearby.remove(this);updateNoticeButton();}
 void setOrderNotices(boolean on){OrderWorker.schedule(this,on);PushBridge.apply(this);OrderWorker.refresh(this);sync();updateNoticeButton();if(tab==3)render();}
 void enableOrderNotices(){if(Nearby.notices(this)){setOrderNotices(true);return;}requestNotification(10,"orders");}
 void requestNotification(int code,String action){
  if(Build.VERSION.SDK_INT>=33&&!Nearby.has(this,Manifest.permission.POST_NOTIFICATIONS)&&(!StoreApi.prefs(this).getBoolean("notice_requested",false)||shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))){
   StoreApi.prefs(this).edit().putBoolean("notice_requested",true).apply();
   requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},code);
  }else{
   StoreApi.prefs(this).edit().putString("pending_permission_action",action).apply();
   settings();
  }
 }
 void settings(){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
 boolean resumePermissionSetup(){
  SharedPreferences p=StoreApi.prefs(this);String action=p.getString("pending_permission_action","");
  if(action.isEmpty())return false;
  p.edit().remove("pending_permission_action").apply();
  h.post(()->{if(!foreground||isFinishing()||isDestroyed())return;
   if(action.equals("all")&&Nearby.notices(this))enableAllNotices();
   else if(action.equals("orders")&&Nearby.notices(this))setOrderNotices(true);
   else if(action.equals("test")&&Nearby.notices(this))Nearby.notify(this,true);
   else if(action.equals("nearby-notice")&&Nearby.notices(this))permissions();
   else if(action.equals("nearby-location")&&Nearby.notices(this)&&Nearby.foreground(this)&&Nearby.background(this))activate();
   else message("لم تكتمل الصلاحيات؛ يمكنك المحاولة من زر الإشعارات");
   if(tab==3)render();
  });
  return true;
 }
 void consent(){new AlertDialog.Builder(this).setTitle("السماح بتنبيه القرب").setMessage("يُستخدم موقعك في الخلفية لتذكيرك عندما تدخل نطاق المحل. لا يُرسل موقعك إلى الخادم. يمكنك استخدام التطبيق دون هذه الميزة وإيقافها في أي وقت.").setPositiveButton("متابعة",(d,w)->permissions()).setNegativeButton("ليس الآن",null).show();}
 void permissions(){
  if(!Nearby.notices(this)){requestNotification(13,"nearby-notice");return;}
  if(!Nearby.foreground(this)){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},11);return;}
  if(!Nearby.background(this)){new AlertDialog.Builder(this).setTitle("السماح بالموقع طوال الوقت").setMessage("لتنبيهك عند الاقتراب حتى والتطبيق مغلق، اختر الموقع ثم السماح طوال الوقت، وليس أثناء استخدام التطبيق فقط. فعّل الموقع الدقيق أيضًا. عند الرجوع سيكتمل التفعيل تلقائيًا.").setPositiveButton("فتح الإعدادات",(d,w)->{if(Build.VERSION.SDK_INT==29)requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION},12);else{StoreApi.prefs(this).edit().putString("pending_permission_action","nearby-location").apply();settings();}}).setNegativeButton("إلغاء",null).show();return;}
  activate();
 }
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){
  super.onRequestPermissionsResult(r,p,g);
  if(r==10||r==13||r==14||r==15){
   StoreApi.prefs(this).edit().putBoolean("notice_requested",true).apply();
   if(Nearby.notices(this)){if(r==15)enableAllNotices();else if(r==10)setOrderNotices(true);else if(r==13)permissions();else Nearby.notify(this,true);}
   else message("الإشعارات غير مفعّلة");
  }else if((r==11&&Nearby.foreground(this))||(r==12&&Nearby.background(this)))permissions();
  updateNoticeButton();if(tab==3)render();
 }
 void activate(){if(activating)return;activating=true;io.execute(()->{try{JSONObject j=StoreApi.request("nearby-config","",null);if(!j.optBoolean("configured"))throw new Exception("حدد موقع المحل أولًا من لوحة الأدمن");double lat=j.getDouble("latitude"),lon=j.getDouble("longitude");if(!Double.isFinite(lat)||!Double.isFinite(lon)||Math.abs(lat)>90||Math.abs(lon)>180)throw new Exception("إحداثيات غير صالحة");Nearby.prefs(this).edit().putString("lat",String.valueOf(lat)).putString("lon",String.valueOf(lon)).putBoolean("enabled",true).putBoolean("registered",false).apply();runOnUiThread(()->{try{Nearby.register(this).addOnCompleteListener(t->{activating=false;Nearby.prefs(this).edit().putBoolean("registered",t.isSuccessful()).putBoolean("enabled",t.isSuccessful()).apply();message(t.isSuccessful()?"تم تفعيل تنبيه الاقتراب":"تعذر التسجيل في خدمات الموقع");updateNoticeButton();if(tab==3)render();});}catch(Exception e){activating=false;Nearby.prefs(this).edit().putBoolean("enabled",false).apply();message("تعذر تفعيل الموقع");}});}catch(Exception e){runOnUiThread(()->{activating=false;message(e.getMessage());});}});}
}
