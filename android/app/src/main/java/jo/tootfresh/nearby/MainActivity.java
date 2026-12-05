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
 LinearLayout root,body,nav;ScrollView scroll;TextView banner;int tab=0;boolean foreground=false,syncing=false,sending=false,activating=false;
 StoreApi.Catalog catalog; JSONObject me=new JSONObject(),fees; String error="",filter="",area="pickup",reqId=null;String openGroup=null;long offset=0;
 final ArrayList<Line> cart=new ArrayList<>();EditText name,phone,address;String nameValue="",phoneValue="",addressValue="";boolean saveProfile=false,saveAddress=false;
 final ArrayList<TextView> countdowns=new ArrayList<>();
 static class Line{StoreApi.Product p;int variant,qty=1;Line(StoreApi.Product p,int v){this.p=p;variant=v;}String price(){return p.prices.get(variant);}String label(){String l=p.labels.get(variant);return p.name+(l.isEmpty()?"":" — "+l);}}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(PURPLE);getWindow().setNavigationBarColor(PURPLE);Nearby.channel(this);PushBridge.apply(this);loadProfile();buildShell();handle(getIntent());render();loadCatalog();sync();h.post(tick);}
 void loadProfile(){SharedPreferences p=StoreApi.prefs(this);saveProfile=p.getBoolean("save_profile",false);if(saveProfile){nameValue=p.getString("name","");phoneValue=p.getString("phone","");}saveAddress=p.getBoolean("save_address",saveProfile&&!p.getString("address","").isEmpty());if(saveAddress){addressValue=p.getString("address","");area=p.getString("saved_area","pickup");}}
 void buildShell(){root=new LinearLayout(this);root.setOrientation(1);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);root.setBackgroundColor(PALE);setContentView(root);
  if(Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((v,in)->{android.graphics.Insets a=in.getInsets(WindowInsets.Type.systemBars());v.setPadding(a.left,a.top,a.right,a.bottom);return in;});
  LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(16),dp(12),dp(16),dp(12));header.setBackgroundColor(PURPLE);
  ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_launcher);header.addView(logo,new LinearLayout.LayoutParams(dp(48),dp(48)));
  TextView title=text("TOOT FRESH\nقهوة • حلويات • عصائر",18,WHITE,true);title.setPadding(dp(12),0,dp(12),0);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));root.addView(header);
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
 void capture(){if(tab==1&&name!=null){nameValue=name.getText().toString();phoneValue=phone.getText().toString();addressValue=address.getText().toString();if(saveAddress)saveDeliveryDetails();}}
 void saveDeliveryDetails(){StoreApi.prefs(this).edit().putBoolean("save_address",true).putString("address",addressValue).putString("saved_area",area).apply();}
 void go(int t){capture();tab=t;render();scroll.scrollTo(0,0);}
 void updateNav(){nav.removeAllViews();String[] titles={"المنيو","السلة ("+cart.stream().mapToInt(x->x.qty).sum()+")","طلباتي","حسابي"};for(int i=0;i<4;i++){final int k=i;TextView t=text(titles[i],13,i==tab?WHITE:PURPLE,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(3),dp(13),dp(3),dp(13));t.setBackground(bg(i==tab?PURPLE:WHITE,10));nav.addView(t,new LinearLayout.LayoutParams(0,-2,1));t.setOnClickListener(v->go(k));}}
 void updateBanner(){banner.setText(error.isEmpty()?(fees==null?"جارٍ الاتصال بالمحل…":"متصل بنظام توت فريش • "+me.optInt("stars")+" / 5 نجوم"):error);banner.setTextColor(error.isEmpty()?INK:0xffb00020);}
 void render(){if(root==null)return;capture();body.removeAllViews();countdowns.clear();name=null;updateBanner();updateNav();if(tab==0)menu();else if(tab==1)basket();else if(tab==2)orders();else account();}
 void handle(Intent i){if(i==null)return;if(i.getBooleanExtra("open_orders",false)){i.removeExtra("open_orders");go(2);}else if(i.getBooleanExtra("open_menu",false)){i.removeExtra("open_menu");go(0);}}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handle(i);}
 @Override protected void onResume(){super.onResume();foreground=true;PushBridge.apply(this);sync();if(tab==3)render();if(!resumePermissionSetup())h.post(this::firstNoticePrompt);}
 @Override protected void onPause(){foreground=false;capture();super.onPause();}
 @Override protected void onDestroy(){h.removeCallbacksAndMessages(null);io.shutdownNow();super.onDestroy();}
 long lastSync=0;final Runnable tick=new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;for(TextView t:countdowns){long eta=(Long)t.getTag();long seconds=Math.max(0,(eta-System.currentTimeMillis()-offset+999)/1000);t.setText(seconds==0?"انتهى الوقت المتوقع — راجع حالة التجهيز":String.format(Locale.US,"المتبقي %02d:%02d",seconds/60,seconds%60));}if(foreground&&System.currentTimeMillis()-lastSync>=5000){lastSync=System.currentTimeMillis();sync();}h.postDelayed(this,1000);}};
 void loadCatalog(){io.execute(()->{try{StoreApi.Catalog c=StoreApi.catalog();runOnUiThread(()->{if(isDestroyed())return;catalog=c;if(tab==0)render();});}catch(Exception e){runOnUiThread(()->{error="تعذر تحميل المنيو: "+e.getMessage();updateBanner();if(tab==0)render();});}});}
 void sync(){if(syncing||sending||isDestroyed())return;syncing=true;io.execute(()->{try{String token=StoreApi.member(this);PushBridge.sync(this,token);JSONObject m=StoreApi.request("me",token,null),f=StoreApi.request("delivery",token,null);OrderWorker.check(this,m);runOnUiThread(()->{syncing=false;if(isDestroyed())return;String prior=memberState(me);String oldFees=fees==null?"":fees.toString();me=m;fees=f;offset=m.optLong("server_now",System.currentTimeMillis())-System.currentTimeMillis();error="";updateBanner();if(tab==2&&!prior.equals(memberState(m))||tab==3&&!prior.equals(memberState(m))||tab==1&&(!oldFees.equals(f.toString())||!prior.equals(memberState(m)))&&name!=null&&!name.hasFocus()&&!phone.hasFocus()&&!address.hasFocus())render();});}catch(Exception e){runOnUiThread(()->{syncing=false;error="الاتصال: "+e.getMessage();updateBanner();});}});}
 String memberState(JSONObject m){return m.optInt("stars")+"|"+m.optString("id")+"|"+m.optString("orders");}
 void menu(){heading(body,"أهلاً بك في توت فريش");paragraph(body,"اختار اللي بتحبه، واطلبه مباشرة من التطبيق.");
  compactContact();
  if(catalog==null){paragraph(body,"جارٍ تحميل قائمة المنتجات…");button(body,"إعادة المحاولة",v->loadCatalog());return;}
  if(!catalog.photos.isEmpty())gallery();
  EditText search=new EditText(this);search.setSingleLine(true);search.setHint("ابحث عن صنف…");search.setText(filter);body.addView(search);
  HorizontalScrollView shortcutsScroll=new HorizontalScrollView(this);shortcutsScroll.setHorizontalScrollBarEnabled(false);body.addView(shortcutsScroll);
  LinearLayout shortcuts=new LinearLayout(this);shortcuts.setOrientation(LinearLayout.HORIZONTAL);shortcuts.setPadding(0,dp(8),0,dp(8));shortcutsScroll.addView(shortcuts);
  LinearLayout list=new LinearLayout(this);list.setOrientation(1);body.addView(list);
  drawProducts(list);drawShortcuts(shortcuts,list);
  search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){filter=s.toString();drawProducts(list);drawShortcuts(shortcuts,list);}public void afterTextChanged(Editable e){}});
 }
 void compactContact(){
  LinearLayout contact=card();
  TextView delivery=text("يوجد خدمة توصيل",14,PURPLE,true);delivery.setGravity(Gravity.CENTER);contact.addView(delivery);
  Button socialToggle=button(contact,"روابط توت فريش والتواصل ▾",v->{});
  LinearLayout social=new LinearLayout(this);social.setGravity(Gravity.CENTER);social.setPadding(0,dp(4),0,dp(4));social.setVisibility(View.GONE);contact.addView(social,new LinearLayout.LayoutParams(-1,-2));
  socialToggle.setOnClickListener(v->{boolean show=social.getVisibility()!=View.VISIBLE;social.setVisibility(show?View.VISIBLE:View.GONE);socialToggle.setText(show?"إخفاء روابط التواصل ▴":"روابط توت فريش والتواصل ▾");});
  socialIcon(social,"Facebook","فيسبوك",0xff1877f2,"https://www.facebook.com/share/1BvefuWMkc/");
  socialIcon(social,"Instagram","إنستغرام",0xffc13584,"https://www.instagram.com/toot.fresh4/");
  socialIcon(social,"TikTok","تيك توك",0xff171717,"https://www.tiktok.com/@toot.fresh2");
  socialIcon(social,"Snapchat","سناب شات",0xfffffc00,"https://www.snapchat.com/add/tootfresh26");
  socialIcon(social,"Maps","موقع المحل",0xff4285f4,"https://maps.app.goo.gl/MM3mmaZFoAzEiBM4A");
  TextView number=text("0796777516  ·  تواصل معنا",15,PURPLE,true);number.setGravity(Gravity.CENTER);number.setMinHeight(dp(44));number.setBackground(bg(PALE,12));number.setContentDescription("التواصل مع توت فريش على الرقم 0796777516");contact.addView(number,new LinearLayout.LayoutParams(-1,-2));number.setOnClickListener(v->contactPhone());
 }
 void contactPhone(){new AlertDialog.Builder(this).setTitle("تواصل معنا — 0796777516").setItems(new String[]{"اتصال هاتفي","مراسلة عبر واتساب"},(d,which)->openLink(which==0?"tel:0796777516":"https://wa.me/962796777516")).setNegativeButton("إلغاء",null).show();}
 void socialIcon(LinearLayout row,String kind,String label,int color,String url){
  LinearLayout cell=new LinearLayout(this);cell.setGravity(Gravity.CENTER);cell.setPadding(dp(2),dp(3),dp(2),dp(3));row.addView(cell,new LinearLayout.LayoutParams(0,dp(50),1));
  SocialMark mark=new SocialMark(this,kind,color);cell.addView(mark,new LinearLayout.LayoutParams(dp(36),dp(36)));
  cell.setContentDescription(label);cell.setFocusable(true);cell.setClickable(true);cell.setOnClickListener(v->openLink(url));
 }
 static class SocialMark extends View{
  final String kind;final int color;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  SocialMark(Context c,String k,int bg){super(c);kind=k;color=bg;}
  @Override protected void onDraw(Canvas c){super.onDraw(c);c.save();c.scale(getWidth()/36f,getHeight()/36f);p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawRoundRect(0,0,36,36,10,10,p);p.setColor(0xffffffff);
   if(kind.equals("Instagram")){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.3f);c.drawRoundRect(8,8,28,28,5,5,p);c.drawCircle(18,18,5,p);p.setStyle(Paint.Style.FILL);c.drawCircle(24,12,1.5f,p);}
   else if(kind.equals("Facebook")){p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(33);p.setTextAlign(Paint.Align.CENTER);c.drawText("f",19,33,p);}
   else if(kind.equals("TikTok")){p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(28);p.setTextAlign(Paint.Align.CENTER);c.drawText("♪",18,27,p);}
   else if(kind.equals("Snapchat")){Path q=new Path();q.moveTo(18,7);q.cubicTo(11,7,11,13,11,17);q.cubicTo(8,18,5,18,7,21);q.lineTo(12,24);q.cubicTo(12,27,14,26,16,27);q.quadTo(18,30,20,27);q.cubicTo(22,26,24,27,24,24);q.lineTo(29,21);q.cubicTo(31,18,28,18,25,17);q.cubicTo(25,13,25,7,18,7);q.close();c.drawPath(q,p);p.setColor(0xff222222);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.1f);c.drawPath(q,p);}
   else {Path q=new Path();q.moveTo(18,30);q.cubicTo(14,23,9,19,9,14);q.cubicTo(9,3,27,3,27,14);q.cubicTo(27,19,22,23,18,30);q.close();c.drawPath(q,p);p.setColor(color);c.drawCircle(18,14,3,p);}
   c.restore();
  }
 }
 void openLink(String url){try{startActivity(new Intent(url.startsWith("tel:")?Intent.ACTION_DIAL:Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){message("تعذر فتح الرابط");}}
 void gallery(){HorizontalScrollView hs=new HorizontalScrollView(this);LinearLayout row=new LinearLayout(this);hs.addView(row);body.addView(hs);int limit=Math.min(8,catalog.photos.size());for(int i=0;i<limit;i++){String[] photo=catalog.photos.get(i);LinearLayout item=new LinearLayout(this);item.setOrientation(1);item.setPadding(dp(3),dp(3),dp(3),dp(8));ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setOnClickListener(v->showPhoto(photo));item.addView(image,new LinearLayout.LayoutParams(dp(145),dp(105)));TextView label=text(photo[0],12,INK,true);label.setMaxLines(2);item.addView(label,new LinearLayout.LayoutParams(dp(145),-2));row.addView(item);io.execute(()->{try{byte[] raw=Base64.decode(photo[1].substring(photo[1].indexOf(',')+1),Base64.DEFAULT);BitmapFactory.Options o=new BitmapFactory.Options();o.inSampleSize=2;Bitmap bitmap=BitmapFactory.decodeByteArray(raw,0,raw.length,o);runOnUiThread(()->image.setImageBitmap(bitmap));}catch(Exception ignored){}});}}
 void showPhoto(String[] photo){io.execute(()->{try{byte[] raw=Base64.decode(photo[1].substring(photo[1].indexOf(',')+1),Base64.DEFAULT);BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(raw,0,raw.length,o);int sample=1;while(Math.max(o.outWidth,o.outHeight)/sample>1800)sample*=2;o.inJustDecodeBounds=false;o.inSampleSize=sample;Bitmap bitmap=BitmapFactory.decodeByteArray(raw,0,raw.length,o);if(bitmap==null)return;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;ImageView full=new ImageView(this);full.setAdjustViewBounds(true);full.setScaleType(ImageView.ScaleType.FIT_CENTER);full.setImageBitmap(bitmap);new AlertDialog.Builder(this).setTitle(photo[0]).setView(full).setPositiveButton("إغلاق",null).show();});}catch(Exception e){runOnUiThread(()->message("تعذر فتح الصورة"));}});}
 void drawShortcuts(LinearLayout shortcuts,LinearLayout list){
  shortcuts.removeAllViews();if(catalog==null)return;
  LinkedHashSet<String> groups=new LinkedHashSet<>();String query=filter.trim().toLowerCase(Locale.ROOT);
  for(StoreApi.Product p:catalog.products){
   String g=p.group==null||p.group.trim().isEmpty()?"أصناف توت فريش":p.group.trim();
   if(query.isEmpty()||p.name.toLowerCase(Locale.ROOT).contains(query)||g.toLowerCase(Locale.ROOT).contains(query))groups.add(g);
  }
  for(String group:groups){
   LinearLayout tile=new LinearLayout(this);tile.setOrientation(1);tile.setGravity(Gravity.CENTER);
   tile.setBackground(bg(WHITE,12));tile.setPadding(dp(5),dp(6),dp(5),dp(6));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(88),dp(108));lp.setMargins(dp(4),0,dp(4),0);shortcuts.addView(tile,lp);
   ImageView photo=new ImageView(this);photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
   photo.setBackground(bg(PALE,10));boolean matched=false;
   for(String[] item:catalog.photos){
    String alt=item[0]==null?"":item[0].toLowerCase(Locale.ROOT);
    if(!alt.contains(group.toLowerCase(Locale.ROOT))&&!group.toLowerCase(Locale.ROOT).contains(alt)||alt.isEmpty())continue;
    try{String data=item[1];byte[] bytes=Base64.decode(data.substring(data.indexOf(',')+1),Base64.DEFAULT);Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length);if(bitmap!=null){photo.setImageBitmap(bitmap);matched=true;break;}}catch(Exception ignored){}
   }
   if(!matched){photo.setImageResource(R.drawable.ic_launcher);photo.setScaleType(ImageView.ScaleType.FIT_CENTER);}
   tile.addView(photo,new LinearLayout.LayoutParams(dp(70),dp(70)));
   TextView label=text(group,11,PURPLE,true);label.setGravity(Gravity.CENTER);label.setMaxLines(2);tile.addView(label,new LinearLayout.LayoutParams(-1,dp(30)));
   tile.setContentDescription("انتقل إلى قسم "+group);
   tile.setOnClickListener(v->{openGroup=group;drawProducts(list,group);});
  }
 }
 void drawProducts(LinearLayout list){drawProducts(list,null);}
 void drawProducts(LinearLayout list,String scrollGroup){
  list.removeAllViews();
  LinkedHashMap<String,ArrayList<StoreApi.Product>> groups=new LinkedHashMap<>();
  String query=filter.trim().toLowerCase(Locale.ROOT);
  for(StoreApi.Product p:catalog.products){
   String group=p.group==null||p.group.trim().isEmpty()?"أصناف توت فريش":p.group.trim();
   if(!query.isEmpty()&&!p.name.toLowerCase(Locale.ROOT).contains(query)&&!group.toLowerCase(Locale.ROOT).contains(query))continue;
   groups.computeIfAbsent(group,k->new ArrayList<>()).add(p);
  }
  if(groups.isEmpty()){paragraph(list,"لا توجد أصناف مطابقة للبحث.");return;}
  for(Map.Entry<String,ArrayList<StoreApi.Product>> entry:groups.entrySet()){
   final String group=entry.getKey();
   boolean expanded=group.equals(openGroup);
   Button section=new Button(this);
   section.setAllCaps(false);section.setTextSize(19);section.setTypeface(null,Typeface.BOLD);
   section.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);section.setTextColor(expanded?WHITE:PURPLE);
   section.setBackground(bg(expanded?PURPLE:WHITE,14));section.setMinHeight(dp(60));
   section.setPadding(dp(16),dp(12),dp(16),dp(12));
   section.setText(group+"   "+(expanded?"▴":"▾"));
   section.setContentDescription(group+"، "+entry.getValue().size()+" أصناف، "+(expanded?"مفتوح، اضغط للإغلاق":"مغلق، اضغط للفتح"));
   LinearLayout.LayoutParams headerParams=new LinearLayout.LayoutParams(-1,-2);
   headerParams.setMargins(0,dp(5),0,dp(8));list.addView(section,headerParams);
   section.setOnClickListener(v->{openGroup=group.equals(openGroup)?null:group;drawProducts(list,group);});
   if(group.equals(scrollGroup))scroll.post(()->{if(tab==0&&section.isAttachedToWindow())scroll.smoothScrollTo(0,Math.max(0,list.getTop()+section.getTop()-dp(8)));});
   if(expanded)for(StoreApi.Product p:entry.getValue())drawProductRow(list,p);
  }
 }
 void drawProductRow(LinearLayout list,StoreApi.Product p){
  LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setBackground(bg(WHITE,12));row.setPadding(dp(10),dp(4),dp(10),dp(4));LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.setMargins(0,0,0,dp(6));list.addView(row,params);
  TextView t=text(p.name+"\n"+StoreApi.money(StoreApi.fils(p.prices.get(0)))+(p.prices.size()>1?" • أحجام":"") ,15,INK,true);row.addView(t,new LinearLayout.LayoutParams(0,-2,1));Button add=new Button(this);add.setText("+");add.setTextColor(WHITE);add.setBackground(bg(PURPLE,10));row.addView(add,new LinearLayout.LayoutParams(dp(48),dp(44)));add.setContentDescription("إضافة "+p.name);add.setOnClickListener(v->choose(p));
 }
 void choose(StoreApi.Product p){if(p.prices.size()==1){add(p,0);return;}String[] labels=new String[p.prices.size()];for(int i=0;i<labels.length;i++)labels[i]=(p.labels.get(i).isEmpty()?"":p.labels.get(i)+" — ")+StoreApi.money(StoreApi.fils(p.prices.get(i)));new AlertDialog.Builder(this).setTitle(p.name).setItems(labels,(d,w)->add(p,w)).show();}
 void add(StoreApi.Product p,int v){if(sending)return;for(Line x:cart)if(x.p.id.equals(p.id)&&x.price().equals(p.prices.get(v))){if(x.qty<20)x.qty++;reqId=null;updateNav();message("تمت الإضافة للسلة");return;}if(cart.size()>=50){message("السلة ممتلئة");return;}cart.add(new Line(p,v));reqId=null;updateNav();message("تمت الإضافة للسلة");}
 long gross(){long n=0;for(Line l:cart)n+=(long)StoreApi.fils(l.price())*l.qty;return n;}
 long subtotal(){return me.optInt("stars")==5?0:gross();}
 JSONObject areaData(){JSONObject a=fees==null?null:fees.optJSONObject("areas");return a==null?null:a.optJSONObject(area);}
 EditText field(LinearLayout l,String hint,String value,int type){EditText e=new EditText(this);e.setHint(hint);e.setText(value);e.setInputType(type);e.setTextSize(16);e.setSingleLine(true);l.addView(e);e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){reqId=null;}public void afterTextChanged(Editable x){}});return e;}
 void basket(){heading(body,"سلة المشتريات");if(cart.isEmpty()){paragraph(body,"السلة فارغة.");button(body,"تصفح المنيو",v->go(0));return;}for(Line x:new ArrayList<>(cart)){LinearLayout c=card();paragraph(c,x.qty+" × "+x.label()+" — "+StoreApi.money((long)StoreApi.fils(x.price())*x.qty));LinearLayout controls=new LinearLayout(this);c.addView(controls);String[] labels={"زيادة","ناقص","حذف"};for(int i=0;i<3;i++){final int k=i;Button b=new Button(this);b.setText(labels[i]);b.setEnabled(!sending);controls.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnClickListener(v->{capture();if(k==0&&x.qty<20)x.qty++;if(k==1&&--x.qty==0||k==2)cart.remove(x);reqId=null;render();});}}
  LinearLayout c=card();heading(c,"بيانات الطلب");name=field(c,"اسم الزبون",nameValue,1);phone=field(c,"رقم الهاتف",phoneValue,3);address=field(c,"العنوان / الشارع وأقرب معلم",addressValue,1);
  CheckBox saveLocation=new CheckBox(this);saveLocation.setText("حفظ عنواني ومنطقة التوصيل");saveLocation.setChecked(saveAddress);c.addView(saveLocation);saveLocation.setEnabled(!sending);saveLocation.setOnCheckedChangeListener((v,b)->{addressValue=address.getText().toString();saveAddress=b;if(b)saveDeliveryDetails();else StoreApi.prefs(this).edit().putBoolean("save_address",false).remove("address").remove("saved_area").apply();});
  address.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){addressValue=s.toString();if(saveAddress)saveDeliveryDetails();}public void afterTextChanged(Editable e){}});
  CheckBox save=new CheckBox(this);save.setText("حفظ الاسم ورقم الهاتف على هذا الجهاز");save.setChecked(saveProfile);c.addView(save);save.setEnabled(!sending);save.setOnCheckedChangeListener((v,b)->{saveProfile=b;if(b)StoreApi.prefs(this).edit().putBoolean("save_profile",true).putString("name",name.getText().toString()).putString("phone",phone.getText().toString()).apply();else StoreApi.prefs(this).edit().remove("name").remove("phone").putBoolean("save_profile",false).apply();});
  JSONObject all=fees==null?null:fees.optJSONObject("areas");ArrayList<String> keys=new ArrayList<>(),labels=new ArrayList<>();if(all!=null){Iterator<String> it=all.keys();while(it.hasNext()){String k=it.next();JSONObject a=all.optJSONObject(k);if(a!=null&&a.optBoolean("enabled")&&(k.equals("pickup")||fees.optBoolean("enabled"))){keys.add(k);labels.add(a.optString("name")+" • "+StoreApi.money(a.optLong("fee")));}}}
  if(!keys.contains(area)&&!keys.isEmpty())area=keys.get(0);paragraph(c,"طريقة الاستلام / منطقة التوصيل");if(!keys.isEmpty()){Spinner sp=new Spinner(this);ArrayAdapter<String> ad=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels);sp.setAdapter(ad);sp.setSelection(keys.indexOf(area));sp.setEnabled(!sending);c.addView(sp);sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> x){}public void onItemSelected(AdapterView<?> a,View v,int p,long id){if(!keys.get(p).equals(area)){capture();area=keys.get(p);if(saveAddress)saveDeliveryDetails();reqId=null;render();}}});}
  JSONObject d=areaData();long fee=d==null?0:d.optLong("fee");paragraph(c,"قيمة الأصناف: "+StoreApi.money(gross())+"\nخصم الولاء: "+StoreApi.money(gross()-subtotal())+"\nالتوصيل: "+StoreApi.money(fee));heading(c,"الإجمالي "+StoreApi.money(subtotal()+fee));Button send=button(c,sending?"جارٍ إرسال الطلب…":"إرسال الطلب للمحل",v->send());send.setEnabled(!sending&&d!=null&&!pendingOrder());if(pendingOrder())paragraph(c,"يوجد طلب معلق بانتظار موافقة المحل.");name.setEnabled(!sending);phone.setEnabled(!sending);address.setEnabled(!sending);}
 boolean pendingOrder(){JSONArray a=me.optJSONArray("orders");if(a!=null)for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&o.optString("status").equals("pending"))return true;}return false;}
 void send(){if(sending||cart.isEmpty()||areaData()==null)return;capture();if(!Nearby.notices(this)||!StoreApi.prefs(this).getBoolean("order_notices",false)){new AlertDialog.Builder(this).setTitle("تفعيل إشعارات الطلب").setMessage("فعّل إشعارات الطلب لتصلك الموافقة ووقت التجهيز والجاهزية. لا يلزم تفعيل الموقع لإرسال الطلب.").setPositiveButton("تفعيل",(d,w)->enableOrderNotices()).setNegativeButton("إلغاء",null).show();return;}PushBridge.apply(this);String n=nameValue.trim(),p=phoneValue.trim().replaceAll("[\\s()\\-]",""),a=area.equals("pickup")?"":addressValue.trim();if(n.length()<2||!p.matches("(07[0-9]{8}|\\+9627[0-9]{8}|009627[0-9]{8})")||!area.equals("pickup")&&a.length()<5){message("أدخل الاسم والهاتف الأردني والعنوان عند التوصيل");return;}try{
  if(reqId==null)reqId=UUID.randomUUID().toString();JSONArray items=new JSONArray();for(Line x:cart)items.put(StoreApi.obj("product",x.p.id,"price",x.price(),"qty",x.qty));
  JSONObject data=StoreApi.obj("id",reqId,"items",items,"customer_name",n,"phone",p,"address",a,"area",area,"quoted_fee",areaData().optLong("fee"),"quoted_subtotal",subtotal(),"push_id",PushBridge.orderID(this));
  sending=true;render();io.execute(()->{try{String token=StoreApi.member(this);PushBridge.sync(this,token);String pushId=PushBridge.id(this);for(int attempt=0;attempt<12&&pushId.isEmpty();attempt++){Thread.sleep(1000);pushId=PushBridge.id(this);}if(pushId.isEmpty())throw new IllegalStateException("لم يكتمل تسجيل الجهاز لدى OneSignal. تحقق من الإنترنت وصلاحية الإشعارات، ثم أعد الإرسال؛ السلة محفوظة.");data.put("push_id",pushId);StoreApi.request("order",token,data);if(StoreApi.prefs(this).getBoolean("marketing_reminders",false))try{scheduleReminders(true,true);}catch(Exception e){android.util.Log.w("TOOT-REMINDER","Reminder scheduling failed",e);}StoreApi.prefs(this).edit().putString("orderstate-"+data.optString("id"),"pending/").apply();if(saveProfile)StoreApi.prefs(this).edit().putBoolean("save_profile",true).putString("name",n).putString("phone",p).apply();try{JSONObject updated=StoreApi.request("me",token,null);OrderWorker.check(this,updated);}catch(Exception ignored){}runOnUiThread(()->{sending=false;cart.clear();reqId=null;message("تم إرسال الطلب");go(2);sync();});}catch(Exception e){runOnUiThread(()->{sending=false;message(e.getMessage());render();sync();});}});
 }catch(Exception e){message("تعذر إعداد الطلب");}}
 void orders(){heading(body,"متابعة طلباتي");button(body,"تحديث الحالة",v->sync());JSONArray arr=me.optJSONArray("orders");if(arr==null||arr.length()==0){paragraph(body,"لا توجد طلبات حتى الآن.");return;}for(int i=0;i<arr.length();i++){JSONObject o=arr.optJSONObject(i);if(o==null)continue;LinearLayout c=card();heading(c,StoreApi.status(o));String id=o.optString("id");paragraph(c,"طلب #"+id.substring(0,Math.min(8,id.length()))+" • "+StoreApi.money(StoreApi.orderTotal(o)));JSONArray items=o.optJSONArray("items");if(items==null)try{items=new JSONArray(o.optString("items","[]"));}catch(Exception ignored){}if(items!=null)for(int j=0;j<items.length();j++){JSONObject item=items.optJSONObject(j);if(item!=null)paragraph(c,item.optInt("qty")+" × "+item.optString("name"));}JSONObject d=o.optJSONObject("details");if(d!=null){paragraph(c,d.optString("area_name"));if(o.optString("status").equals("approved")&&d.optString("stage").equals("preparing")&&d.optLong("eta_at")>0){TextView timer=text("",24,PURPLE,true);timer.setTag(d.optLong("eta_at"));c.addView(timer);countdowns.add(timer);}}}}
 void account(){heading(body,"حسابي");LinearLayout c=card();heading(c,"بطاقة الولاء");paragraph(c,"5 طلبات والسادس مجانًا");int stars=me.optInt("stars");StringBuilder marks=new StringBuilder();for(int i=0;i<5;i++)marks.append(i<stars?"★":"☆");heading(c,marks.toString());paragraph(c,stars+" / 5 نجوم — "+(stars==5?"طلب المكافأة التالي وفق نظام المحل":"كل طلب مؤكد يضيف نجمة"));paragraph(c,"عضوية "+me.optString("id","—"));LinearLayout review=card();heading(review,"رأيك يهمنا");paragraph(review,"★★★★★");button(review,"قيّمنا على Google",v->openLink("https://search.google.com/local/writereview?placeid=ChIJ09eOTQD1GxURxpyX5MRzoUA"));button(body,"إعدادات الخصوصية",v->privacyOptions());paragraph(body,"الإصدار 2.2.4 — الحساب والطلب مرتبطان بخادم توت فريش.");}
 void privacyOptions(){
  String[] options={"تفعيل الإشعارات","إيقاف تذكير اشتقنالك وتنبيه القرب","صلاحيات الهاتف"};
  new AlertDialog.Builder(this).setTitle("إعدادات الخصوصية").setItems(options,(d,which)->{
   if(which==0)allNoticePrompt();
   else if(which==1){if(activating){message("جارٍ تفعيل الموقع؛ حاول مجددًا بعد انتهاء العملية");return;}scheduleReminders(false);Nearby.prefs(this).edit().putBoolean("enabled",false).putBoolean("registered",false).apply();Nearby.remove(this);message("تم إيقاف التذكيرات وتنبيه القرب؛ إشعارات الطلبات ما زالت مفعّلة حسب صلاحيات الهاتف.");}
   else settings();
  }).setNegativeButton("إغلاق",null).show();
 }

 boolean allNoticesReady(){return Nearby.notices(this)&&StoreApi.prefs(this).getBoolean("order_notices",false)&&!PushBridge.id(this).isEmpty()&&Nearby.enabled(this)&&Nearby.foreground(this)&&Nearby.background(this)&&Nearby.prefs(this).getBoolean("registered",false)&&StoreApi.prefs(this).getBoolean("marketing_reminders",false);}
 void firstNoticePrompt(){
  if(!foreground||isFinishing()||isDestroyed())return;
  SharedPreferences p=StoreApi.prefs(this);
  if(p.getBoolean("all_notice_prompt_v3",false)||allNoticesReady())return;
  p.edit().putBoolean("all_notice_prompt_v3",true).apply();
  allNoticePrompt();
 }
 void allNoticePrompt(){
  new AlertDialog.Builder(this).setTitle("تفعيل جميع الإشعارات")
   .setMessage("لتصلك إشعارات قبول الطلب والجاهزية، وتذكير اشتقنالك كل يومين وتنبيه القرب ضمن 150 مترًا. يتطلب تنبيه القرب إذن الموقع الدقيق في الخلفية؛ لا يُرسل موقعك للخادم. يمكنك رفض الموقع أو إيقاف التذكيرات من إعدادات الخصوصية دون منع الطلب.")
   .setPositiveButton("تفعيل جميع الإشعارات",(d,w)->{if(Nearby.notices(this))completeAllNoticeSetup();else requestNotification(15,"all-notices");})
   .setNegativeButton("ليس الآن",null).show();
 }
 void completeAllNoticeSetup(){if(!Nearby.notices(this))return;setOrderNotices(true);scheduleReminders(true);permissions();}
 void scheduleReminders(boolean on){scheduleReminders(on,false);}
 void scheduleReminders(boolean on,boolean restart){
  StoreApi.prefs(this).edit().putBoolean("marketing_reminders",on).apply();
  androidx.work.WorkManager w=androidx.work.WorkManager.getInstance(this);
  if(!on){w.cancelUniqueWork("toot-visit-reminder");getSystemService(NotificationManager.class).cancel(203);return;}
  androidx.work.PeriodicWorkRequest req=new androidx.work.PeriodicWorkRequest.Builder(VisitReminder.class,2,TimeUnit.DAYS).setInitialDelay(2,TimeUnit.DAYS).build();
  w.enqueueUniquePeriodicWork("toot-visit-reminder",restart?androidx.work.ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE:androidx.work.ExistingPeriodicWorkPolicy.KEEP,req);
 }
 public static class VisitReminder extends androidx.work.Worker{
  public VisitReminder(Context c,androidx.work.WorkerParameters p){super(c,p);}
  @Override public Result doWork(){
   Context c=getApplicationContext();
   if(!Nearby.notices(c)||!StoreApi.prefs(c).getBoolean("marketing_reminders",false))return Result.success();
   NotificationManager nm=c.getSystemService(NotificationManager.class);
   String channel="toot-reminder";
   nm.createNotificationChannel(new NotificationChannel(channel,"تذكير توت فريش",NotificationManager.IMPORTANCE_DEFAULT));
   Intent i=new Intent(c,MainActivity.class).putExtra("open_menu",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
   PendingIntent pi=PendingIntent.getActivity(c,203,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   String body="اشتقنالك! توت فريش بانتظارك، نوّرنا اليوم.";
   nm.notify(203,new Notification.Builder(c,channel).setSmallIcon(R.drawable.ic_notice).setContentTitle("TOOT FRESH — اشتقنالك").setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(pi).setAutoCancel(true).build());
   return Result.success();
  }
 }
 void setOrderNotices(boolean on){OrderWorker.schedule(this,on);PushBridge.apply(this);OrderWorker.refresh(this);sync();if(tab==3)render();}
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
   if(action.equals("all-notices")&&Nearby.notices(this))completeAllNoticeSetup();
   else if(action.equals("orders")&&Nearby.notices(this))setOrderNotices(true);
   else if(action.equals("test")&&Nearby.notices(this))Nearby.notify(this,true);
   else if(action.equals("nearby-notice")&&Nearby.notices(this))permissions();
   else if(action.equals("nearby-foreground")&&Nearby.foreground(this))permissions();
   else if(action.equals("nearby-location")&&Nearby.notices(this)&&Nearby.foreground(this)&&Nearby.background(this))activate();
   else message("لم تكتمل الصلاحيات؛ يمكنك المحاولة من إعدادات الخصوصية في حسابي");
   if(tab==3)render();
  });
  return true;
 }
 void permissions(){
  if(!Nearby.notices(this)){requestNotification(13,"nearby-notice");return;}
  if(!Nearby.foreground(this)){
   SharedPreferences p=StoreApi.prefs(this);
   if(p.getBoolean("nearby_location_requested",false)&&!shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)&&!Nearby.has(this,Manifest.permission.ACCESS_COARSE_LOCATION)){
    p.edit().putString("pending_permission_action","nearby-foreground").apply();settings();return;
   }
   p.edit().putBoolean("nearby_location_requested",true).apply();requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},11);return;
  }
  if(!Nearby.background(this)){new AlertDialog.Builder(this).setTitle("الموقع بالخلفية").setMessage("اختر الموقع ثم السماح طوال الوقت. عند الرجوع سيكتمل التفعيل تلقائيًا.").setPositiveButton("فتح الإعدادات",(d,w)->{if(Build.VERSION.SDK_INT==29)requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION},12);else{StoreApi.prefs(this).edit().putString("pending_permission_action","nearby-location").apply();settings();}}).setNegativeButton("إلغاء",null).show();return;}
  activate();
 }
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){
  super.onRequestPermissionsResult(r,p,g);
  if(r==10||r==13||r==14||r==15){
   StoreApi.prefs(this).edit().putBoolean("notice_requested",true).apply();
   if(Nearby.notices(this)){if(r==15)completeAllNoticeSetup();else if(r==10)setOrderNotices(true);else if(r==13)permissions();else Nearby.notify(this,true);}
   else message("الإشعارات غير مفعّلة");
  }else if((r==11&&Nearby.foreground(this))||(r==12&&Nearby.background(this)))permissions();
  else if(r==11||r==12)message("تنبيه القرب اختياري؛ يمكنك الطلب دون تفعيله");
  if(tab==3)render();
 }
 void activate(){if(activating)return;activating=true;io.execute(()->{try{JSONObject j=StoreApi.request("nearby-config","",null);if(!j.optBoolean("configured"))throw new Exception("حدد موقع المحل أولًا من لوحة الأدمن");double lat=j.getDouble("latitude"),lon=j.getDouble("longitude");if(!Double.isFinite(lat)||!Double.isFinite(lon)||Math.abs(lat)>90||Math.abs(lon)>180)throw new Exception("إحداثيات غير صالحة");Nearby.prefs(this).edit().putString("lat",String.valueOf(lat)).putString("lon",String.valueOf(lon)).putBoolean("enabled",true).putBoolean("registered",false).apply();runOnUiThread(()->{try{Nearby.register(this).addOnCompleteListener(t->{activating=false;Nearby.prefs(this).edit().putBoolean("registered",t.isSuccessful()).putBoolean("enabled",t.isSuccessful()).apply();message(t.isSuccessful()?"تم تفعيل تنبيه الاقتراب":"تعذر التسجيل في خدمات الموقع");if(tab==3)render();});}catch(Exception e){activating=false;Nearby.prefs(this).edit().putBoolean("enabled",false).apply();message("تعذر تفعيل الموقع");}});}catch(Exception e){runOnUiThread(()->{activating=false;message(e.getMessage());});}});}
}
