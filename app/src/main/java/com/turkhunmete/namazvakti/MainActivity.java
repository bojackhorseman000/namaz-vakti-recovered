package com.turkhunmete.namazvakti;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.util.Log;
import android.view.*;
import android.webkit.*;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;

public final class MainActivity extends Activity {
 private static final String URL="file:///android_asset/index.html";
 private static final int BACKUP=5306,CALENDAR=5307,EXPORT=5308,NOTIFY=5309,LIMIT=8*1024*1024;
 private WebView web;
 private File exportFile;
 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  getWindow().setStatusBarColor(0xff000000);getWindow().setNavigationBarColor(0xff000000);
  web=new WebView(this);web.setBackgroundColor(0xff000000);
  WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
  s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setBlockNetworkLoads(true);
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){return !URL.equals(req.getUrl().toString());}
   @Override public boolean shouldOverrideUrlLoading(WebView w,String url){return !URL.equals(url);}
   @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest req){
    String u=req.getUrl().toString();
    if(URL.equals(u)||"file:///android_asset/calendar-v53.js".equals(u))return null;
    return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
   }
   @Override public void onPageFinished(WebView w,String url){sync();}
  });
  web.setWebChromeClient(new WebChromeClient());web.addJavascriptInterface(new Bridge(),"AndroidNotify");setContentView(web);
  if(Build.VERSION.SDK_INT>=35)web.setOnApplyWindowInsetsListener((v,insets)->{
   android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
   v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;
  });
  exportFile=new File(getCacheDir(),"pending-v53-export.json");web.loadUrl(URL);
 }
 @Override protected void onResume(){super.onResume();sync();}
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] result){super.onRequestPermissionsResult(request,permissions,result);sync();}
 private void sync(){if(web!=null)web.evaluateJavascript("if(window.syncV53)window.syncV53()",null);}
 private void message(String m){if(web!=null)web.evaluateJavascript("if(typeof setStatus==='function')setStatus("+JSONObject.quote(m)+")",null);}
 private void permission(){
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFY);
  else if(!AlarmScheduler.notifications(this)){try{if(Build.VERSION.SDK_INT>=26)startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));else startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}catch(Exception e){message("Bildirim ayarı açılamadı.");}}
 }
 private void picker(int code){
  try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/json","text/plain","text/csv","application/octet-stream"});startActivityForResult(i,code);}
  catch(Exception e){message("Dosya seçilemedi: "+e.getMessage());}
 }
 private void export(String name,String content){
  try{
   byte[] bytes=content.getBytes(StandardCharsets.UTF_8);if(bytes.length>LIMIT)throw new IOException("Yedek çok büyük.");
   try(OutputStream out=new FileOutputStream(exportFile)){out.write(bytes);}
   startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,name),EXPORT);
  }catch(Exception e){exportFile.delete();message("Yedek kaydedilemedi: "+e.getMessage());}
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request!=BACKUP&&request!=CALENDAR&&request!=EXPORT)return;
  if(result!=RESULT_OK||data==null||data.getData()==null){if(request==EXPORT)exportFile.delete();message("Dosya işlemi iptal edildi.");return;}
  final Uri uri=data.getData();
  new Thread(()->{
   try{
    if(request==EXPORT){
     if(!exportFile.exists())throw new IOException("Yedek içeriği kayboldu; yeniden dışa aktar.");
     try(InputStream in=new FileInputStream(exportFile);OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
      if(out==null)throw new IOException("Dosya açılamadı.");byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
     }finally{exportFile.delete();}
     runOnUiThread(()->message("Yedek kaydedildi."));return;
    }
    ByteArrayOutputStream bytes=new ByteArrayOutputStream();
    try(InputStream in=getContentResolver().openInputStream(uri)){
     if(in==null)throw new IOException("Dosya açılamadı.");byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(bytes.size()+n>LIMIT)throw new IOException("Dosya 8 MB sınırını aşıyor.");bytes.write(b,0,n);}
    }
    String raw=new String(bytes.toByteArray(),StandardCharsets.UTF_8);
    runOnUiThread(()->{if(web!=null)web.evaluateJavascript("window.__nativeFilePickedV42("+JSONObject.quote(request==BACKUP?"backup":"calendar")+","+JSONObject.quote(uri.toString())+","+JSONObject.quote(raw)+")",null);});
   }catch(Exception e){Log.e("NamazV53","Dosya işlemi",e);runOnUiThread(()->message("Dosya hatası: "+e.getMessage()));}
  }).start();
 }
 public final class Bridge {
  @JavascriptInterface public String permissionState(){return AlarmScheduler.notifications(MainActivity.this)?"granted":"default";}
  @JavascriptInterface public String requestPermission(){runOnUiThread(()->permission());return permissionState();}
  @JavascriptInterface public String alarmState(){return AlarmScheduler.state(MainActivity.this);}
  @JavascriptInterface public void requestExact(){runOnUiThread(()->{if(Build.VERSION.SDK_INT>=31&&!AlarmScheduler.exact(MainActivity.this))try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){message("Tam alarm ayarı açılamadı.");}});}
  @JavascriptInterface public String scheduleAlarms(String json){return AlarmScheduler.configure(MainActivity.this,json);}
  @JavascriptInterface public String getConfirmations(){return AlarmScheduler.getConfirmations(MainActivity.this);}
  @JavascriptInterface public String importTracker(String json,boolean replace){try{AlarmScheduler.importTracker(MainActivity.this,json,replace);return "ok";}catch(Exception e){Log.e("NamazV53","Çetele aktarımı",e);return "Hata: "+e.getMessage();}}
  @JavascriptInterface public void setDone(String date,String prayer,boolean yes){AlarmScheduler.setDone(MainActivity.this,date+"_"+prayer,yes);}
  @JavascriptInterface public void testAlarm(String json){AlarmScheduler.test(MainActivity.this,json);}
  @JavascriptInterface public void show(String title,String options){/* Native scheduler is the only alarm producer. */}
  @JavascriptInterface public void updateStatusData(String ignored){/* Legacy bridge compatibility. */}
  @JavascriptInterface public void saveFile(String name,String content){runOnUiThread(()->export(name,content));}
  @JavascriptInterface public void openBackupImport(){runOnUiThread(()->picker(BACKUP));}
  @JavascriptInterface public void openCalendarImport(){runOnUiThread(()->picker(CALENDAR));}
 }
 @Override protected void onDestroy(){if(web!=null){web.removeJavascriptInterface("AndroidNotify");web.destroy();web=null;}super.onDestroy();}
}
