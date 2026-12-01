package jo.tootfresh.nearby;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
final class StoreApi {
 static final String ROOT="https://toot-fresh-menu.pages.dev/";
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("store-v2",0);}
 static String token(Context c){return prefs(c).getString("token","");}
 static JSONObject request(String path,String token,JSONObject data)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(ROOT+"api/"+path).openConnection();
  c.setConnectTimeout(12000);c.setReadTimeout(15000);c.setUseCaches(false);c.setRequestProperty("Accept","application/json");
  if(!token.isEmpty())c.setRequestProperty("Authorization","Bearer "+token);
  try{
   if(data!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream o=c.getOutputStream()){o.write(data.toString().getBytes(StandardCharsets.UTF_8));}}
   int status=c.getResponseCode();InputStream in=status>=200&&status<300?c.getInputStream():c.getErrorStream();
   if(in==null)throw new IOException("HTTP "+status);
   String raw;try(InputStream stream=in){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=stream.read(buf))!=-1){out.write(buf,0,n);}raw=new String(out.toByteArray(),StandardCharsets.UTF_8);}
   JSONObject j;try{j=new JSONObject(raw);}catch(JSONException e){throw new IOException("استجابة غير صالحة من الخادم ("+status+")");}
   if(status<200||status>=300)throw new IOException(j.optString("error","خطأ "+status));return j;
  }finally{c.disconnect();}
 }
 static synchronized String member(Context c)throws Exception{
  String t=token(c);if(!t.isEmpty())return t;
  JSONObject r=request("register","",new JSONObject());t=r.optString("token");
  if(t.isEmpty())throw new IOException("لم يتم إنشاء العضوية");prefs(c).edit().putString("token",t).apply();return t;
 }
 static class Product{
  String id,name,group;ArrayList<String> prices=new ArrayList<>(),labels=new ArrayList<>();
  Product(String i,String n,String g){id=i;name=n;group=g;}
 }
 static class Catalog{
  ArrayList<Product> products=new ArrayList<>();
  ArrayList<String[]> photos=new ArrayList<>();
 }
 static Catalog cachedCatalog(Context c)throws Exception{
  File file=new File(c.getFilesDir(),"menu-cache.html");
  return parseCatalog(Jsoup.parse(file,"UTF-8",ROOT));
 }
 static Catalog catalog(Context c)throws Exception{
  Document d=Jsoup.connect(ROOT).timeout(20000).maxBodySize(8*1024*1024).get();
  Catalog result=parseCatalog(d);
  android.util.AtomicFile file=new android.util.AtomicFile(new File(c.getFilesDir(),"menu-cache.html"));
  FileOutputStream stream=null;
  try{stream=file.startWrite();stream.write(d.outerHtml().getBytes(StandardCharsets.UTF_8));file.finishWrite(stream);}catch(IOException e){if(stream!=null)file.failWrite(stream);android.util.Log.w("TOOT-CACHE","Menu cache write failed",e);}
  return result;
 }
 static Catalog parseCatalog(Document d)throws Exception{
  Catalog out=new Catalog();
  for(Element el:d.select(".tf-product-actions[data-product][data-name]")){
   String group="أصناف توت فريش";
   for(Element a:el.parents()){
    if(a.hasClass("card")||a.hasClass("inner")||a.hasClass("menuitem")){
     Element h=a.selectFirst("h3, summary");if(h!=null&&!h.text().isEmpty()){group=h.text();break;}
    }
   }
   Product p=new Product(el.attr("data-product"),el.attr("data-name"),group);
   for(Element o:el.select("select option[value]")){String v=o.attr("value");if(v.matches("[0-9]+(\\.[0-9]+)?")){p.prices.add(v);p.labels.add(o.attr("data-label"));}}
   if(p.prices.isEmpty()&&el.attr("data-price").matches("[0-9]+(\\.[0-9]+)?")){p.prices.add(el.attr("data-price"));p.labels.add("");}
   if(!p.prices.isEmpty())out.products.add(p);
  }
  for(Element im:d.select(".photo-button img")){String src=im.attr("src");if(src.startsWith("data:image/jpeg;base64,")||src.startsWith("data:image/png;base64,"))out.photos.add(new String[]{im.attr("alt"),src});}
  if(out.products.isEmpty())throw new IOException("لم يتم العثور على أصناف المنيو المنشور");return out;
 }
 static int fils(String price){return (int)Math.round(Double.parseDouble(price)*1000);}
 static String money(long n){return String.format(Locale.US,"%.2f د.أ",n/1000d);}
 static JSONObject obj(Object... pairs)throws JSONException{JSONObject j=new JSONObject();for(int i=0;i<pairs.length;i+=2)j.put((String)pairs[i],pairs[i+1]);return j;}
 static String status(JSONObject o){
  String s=o.optString("status");JSONObject d=o.optJSONObject("details");
  if(s.equals("pending"))return "بانتظار موافقة المحل";
  if(s.equals("rejected"))return "تم رفض الطلب";
  if(s.equals("approved")){String stage=d==null?"":d.optString("stage");switch(stage){case "preparing":return "قيد التجهيز";case "ready":return "طلبك جاهز";case "out":return "خرج للتوصيل";case "delivered":return "تم التسليم";default:return "تم قبول الطلب";}}
  return s;
 }
 static long orderTotal(JSONObject o){JSONObject d=o.optJSONObject("details");boolean reward=o.optInt("reward",0)==1||o.optBoolean("reward",false);return (reward?0:o.optLong("total",d==null?0:d.optLong("subtotal")))+(d==null?0:d.optLong("delivery_fee"));}
}
