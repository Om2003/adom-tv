package tv.adom.home;

import android.app.Activity;
import android.content.*;
import android.app.AlertDialog;
import android.text.InputType;
import android.widget.*;
import java.util.concurrent.*;
import org.json.JSONObject;
import android.os.Bundle;
import android.net.Uri;
import android.view.View;
import android.view.KeyEvent;
import android.view.inputmethod.InputMethodManager;
import android.webkit.*;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;

public final class Shortcut extends Activity {
 private static final String ORIGIN="https://adom.invalid/";
 private WebView view;
 private boolean ready=false;
 private void run(String js){if(ready)view.evaluateJavascript(js,null);}
 private void fullscreen(){getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);}
 @Override public void onCreate(Bundle state){
  super.onCreate(state);host=this;
  fullscreen();
  view=new WebView(this);
  view.setBackgroundColor(0xff0b0c0f);
  view.setFocusable(true);view.setFocusableInTouchMode(true);
  view.setVerticalScrollBarEnabled(false);view.setHorizontalScrollBarEnabled(false);
  view.setOverScrollMode(View.OVER_SCROLL_NEVER);
  WebSettings s=view.getSettings();
  s.setJavaScriptEnabled(true);
  s.setDomStorageEnabled(true);s.setCacheMode(WebSettings.LOAD_NO_CACHE);
  s.setAllowContentAccess(false);s.setAllowFileAccess(false);
  s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);
  s.setSupportMultipleWindows(false);s.setJavaScriptCanOpenWindowsAutomatically(false);
  s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);
  s.setMediaPlaybackRequiresUserGesture(true);
  s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
  CookieManager.getInstance().setAcceptCookie(false);
  view.setWebViewClient(new WebViewClient(){
   public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}
   public boolean shouldOverrideUrlLoading(WebView w,String url){return true;}
   public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest req){
    Uri u=req.getUrl();
    if("adom.invalid".equals(u.getHost())&&String.valueOf(u.getPath()).matches("/logo/\\d{1,5}\\.webp"))try{return new WebResourceResponse("image/webp",null,getAssets().open("logos"+u.getPath().substring(5)));}catch(Exception e){}
    if(("https".equals(u.getScheme())||"http".equals(u.getScheme())) && "GET".equals(req.getMethod()) && !req.isForMainFrame() && pictures.contains(u.toString()))return null;
    return new WebResourceResponse("text/plain","utf-8",new ByteArrayInputStream(new byte[0]));
   }
   public void onPageFinished(WebView w,String url){ready=true;w.requestFocus();run("window.tvStart && tvStart()");}
  });
  view.addJavascriptInterface(new Remote(),"TVRemote");
  setContentView(view);view.requestFocus();
  try(InputStream in=getAssets().open("home.html"); ByteArrayOutputStream out=new ByteArrayOutputStream()){
   byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
   view.loadDataWithBaseURL(ORIGIN,out.toString("UTF-8"),"text/html","UTF-8",null);
  }catch(Exception e){Toast.makeText(this,"Unable to load ADOM",Toast.LENGTH_LONG).show();finish();}
 }
 private final ExecutorService pool=Executors.newSingleThreadExecutor();
 private final java.util.Set<String> pictures=java.util.Collections.newSetFromMap(new ConcurrentHashMap<String,Boolean>());
 private Source source;
 private boolean working=false;
 private static String[] stream;
 static String[] takeStream(){String[] s=stream;stream=null;return s;}
 private static Shortcut host;private boolean away=false;
 /** Lets the player talk to the interface, which keeps working behind it. */
 static void tell(String js){Shortcut h=host;if(h!=null)h.run(js);}
 interface Link{void got(String url,String err,boolean ended);}
 /** When someone last pressed a button. Only then may the TV take the GloTV session back from the phone. */
 static volatile long pressed=-60000;
 private static boolean chosen(){return android.os.SystemClock.elapsedRealtime()-pressed<20000;}
 private <T> T ask(Source s,boolean chosen,Source.Ask<T> what)throws Exception{
  int had=s.returns;
  try{return s.again(chosen,what);}finally{if(s.returns!=had){android.util.Log.i("ADOM","session had ended, signed in again: "+s.timing);runOnUiThread(()->{if(source==s)run("epg.clear()");});}}
 }
 private String address(Source s,JSONObject o)throws Exception{return o.optBoolean("live")?s.stream(o.getInt("i")):s.libraryStream(o.getString("cmd"),o.optString("series"));}
 void link(JSONObject o,Link back){
  Source s=source;if(s==null){back.got(null,"ADOM isn’t connected to GloTV. Press Back.",false);return;}
  boolean chosen=chosen();
  pool.execute(()->{
   String url=null,err="";boolean ended=false;try{url=ask(s,chosen,()->address(s,o));}catch(Exception e){err=e instanceof Source.Problem?e.getMessage():"";ended=e instanceof Source.Ended;}
   String u=url,m=err;boolean x=ended;runOnUiThread(()->back.got(u,m,x));
  });
 }
 private void begin(String ask){
  Source s=source;if(working||s==null||!hasWindowFocus())return;JSONObject o;
  try{o=new JSONObject(ask);}catch(Exception e){return;}
  boolean live=o.optBoolean("live");if(live&&(o.optInt("i",-1)<0||o.optInt("i")>=s.paths.size()))return;
  working=true;run("busy('Opening…')");
  pool.execute(()->{try{launch(s,new String[]{ask(s,true,()->address(s,o)),o.optString("t"),o.optString("sub"),live?"live":"vod",String.valueOf(o.optInt("from")),o.optBoolean("alts")?"1":"0"});}catch(Exception e){problem(s,e,false);}});
 }
 private final ExecutorService side=Executors.newSingleThreadExecutor();
 private Ratings ratings;private String tmdbKey="";
 /** Copied out of the APK once per version, then memory-mapped so it costs almost no RAM. */
 private Ratings openRatings(){
  try{
   java.io.File f=new java.io.File(getFilesDir(),"ratings-"+getPackageManager().getPackageInfo(getPackageName(),0).versionCode+".bin");
   if(!f.exists()){
    java.io.File[] old=getFilesDir().listFiles((d,n)->n.startsWith("ratings-"));if(old!=null)for(java.io.File o:old)o.delete();
    java.io.File tmp=new java.io.File(getFilesDir(),"ratings-new");
    try(InputStream in=getAssets().open("ratings.bin");java.io.FileOutputStream out=new java.io.FileOutputStream(tmp)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
    if(!tmp.renameTo(f))return null;
   }
   try(java.io.RandomAccessFile r=new java.io.RandomAccessFile(f,"r")){return new Ratings(r.getChannel().map(java.nio.channels.FileChannel.MapMode.READ_ONLY,0,r.length()));}
  }catch(Exception e){return null;}
 }
 private void score(int id,String title,String year,boolean series){
  if(tmdbKey.isEmpty()){run("rateReply("+id+",null)");return;}
  side.execute(()->{
   SharedPreferences p=getSharedPreferences("tmdb",0);String k=(series?"1":"0")+year+Ratings.norm(title),data="null";
   try{
    String had=p.getString(k,"");long now=System.currentTimeMillis()/1000;int bar=had.indexOf('|');
    if(bar>0&&Long.parseLong(had.substring(0,bar))>now)data=had.substring(bar+1);
    else{
     JSONObject r=Tmdb.fetch(tmdbKey,title,year,series);data=r==null?"null":r.toString();
     if(p.getAll().size()>4000)p.edit().clear().apply();
     p.edit().putString(k,(now+(r==null||r.optDouble("r")==0?5:30)*86400L)+"|"+data).apply();
    }
   }catch(Exception e){data="null";}
   String js="rateReply("+id+","+data+")";runOnUiThread(()->run(js));
  });
 }
 /** Original language of a title ("hi", "ko", "en"), remembered for good; "" when there is no confident match. */
 private void origin(int id,String title,String year,boolean series){
  if(tmdbKey.isEmpty()){run("originReply("+id+",null)");return;}
  side.execute(()->{
   SharedPreferences p=getSharedPreferences("origin",0);String k=(series?"1":"0")+year+Ratings.norm(Ratings.tidy(title)),o=p.getString(k,null);
   if(o==null)try{
    JSONObject r=Tmdb.fetch(tmdbKey,title,year,series);o=r==null?"":r.optString("o");if(!o.matches("[a-z]{2,3}"))o="";
    if(p.getAll().size()>8000)p.edit().clear().apply();p.edit().putString(k,o).apply();
   }catch(Exception e){o=null;}
   String js="originReply("+id+","+(o==null?"null":JSONObject.quote(o))+")";runOnUiThread(()->run(js));
  });
 }
 private void drop(){
  Source prev=source;source=null;working=false;stream=null;pictures.clear();if(prev!=null)prev.cancel();
 }
 private void openForm(boolean portal){
  if(isFinishing()||working||source!=null||!hasWindowFocus())return;
  LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(55,14,55,10);
  TextView help=new TextView(this);
  help.setText(portal?"Only use a portal and MAC approved for this player. Signing in may end another session.":"Use your provider’s secure playlist link. Only sign in if it is safe to use this player.");
  box.addView(help);
  EditText url=new EditText(this);url.setHint(portal?"HTTPS portal address":"HTTPS playlist address");url.setSingleLine(true);url.setSaveEnabled(false);
  url.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);box.addView(url);
  EditText mac=new EditText(this);mac.setHint("Provider-assigned MAC");mac.setSingleLine(true);mac.setSaveEnabled(false);
  mac.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);if(portal)box.addView(mac);
  AlertDialog d=new AlertDialog.Builder(this).setTitle(portal?"Connect a Stalker portal":"Open a playlist").setView(box)
   .setNegativeButton("Cancel",null).setPositiveButton("Connect",null).create();
  d.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
  d.show();
  d.getButton(-1).setOnClickListener(v->{
   try{Source s=new Source(url.getText().toString(),mac.getText().toString(),portal);
    url.getText().clear();mac.getText().clear();d.dismiss();connect(s,false);
   }catch(Exception e){help.setText(e instanceof Source.Problem?e.getMessage():"Check the full HTTPS address.");}
  });
 }
 private void problem(Source s,Exception e,boolean clear){
  runOnUiThread(()->{if(source!=s)return;working=false;if(clear)drop();
   String msg=e instanceof Source.Problem?e.getMessage():"ADOM couldn’t read GloTV’s reply. Try again in a few minutes. (Step: "+s.step+", "+e.getClass().getSimpleName()+(s.replyCode>0?", HTTP "+s.replyCode:"")+")";
   run("notice("+JSONObject.quote(msg)+","+JSONObject.quote(s.report)+")");
   if(!s.report.isEmpty()&&hasWindowFocus()&&!isFinishing()){
    String text=s.reason.isEmpty()?"No explanation was supplied in a text field.":s.reason;
    AlertDialog d=new AlertDialog.Builder(Shortcut.this).setTitle("ADOM TV · Portal reply").setMessage(text+"\n\n"+s.report).setPositiveButton("Close",null).create();
    d.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);d.show();
   }
  });
 }
 private java.io.File lists(){return new java.io.File(getFilesDir(),"lists.gz");}
 private void show(Source s)throws Exception{
  runOnUiThread(()->{if(source==s)run("beginCatalog()");});
  for(int i=0;i<s.catalog.length();i+=1000){
   if(s.cancelled)return;
   org.json.JSONArray batch=new org.json.JSONArray();java.util.List<String> images=new java.util.ArrayList<>();
   for(int j=i;j<Math.min(i+1000,s.catalog.length());j++){JSONObject item=s.catalog.getJSONObject(j);if(item.has("poster"))images.add(item.getString("poster"));batch.put(item);}
   String piece=batch.toString();runOnUiThread(()->{if(source==s){pictures.addAll(images);run("appendCatalog("+piece+")");}});
  }
  runOnUiThread(()->{if(source==s){working=false;run("showCatalog("+s.vodCategories+")");}});
 }
 /** Opens from the saved list at once and signs in behind it. Requests wait their turn, so nothing is sent before sign-in. */
 private void connect(Source s,boolean quick){
  if(working||source!=null)return;
  source=s;working=true;run("busy('Loading your listings…')");
  pool.execute(()->{
   long t0=android.os.SystemClock.elapsedRealtime();boolean fast=false;
   try{
    if(ratings==null)ratings=openRatings();s.ratings=ratings;
    fast=quick&&s.identity!=null&&s.restore(lists());
    if(fast){
     show(s);long t1=android.os.SystemClock.elapsedRealtime();
     try{s.signIn();}catch(Source.Problem e){throw e;}catch(Exception e){Thread.sleep(2500);if(s.cancelled)return;s.signIn();}
     android.util.Log.i("ADOM","opened from saved list in "+(t1-t0)+" ms, signed in after "+(android.os.SystemClock.elapsedRealtime()-t0)+" ms: "+s.timing);
     long age=System.currentTimeMillis()-lists().lastModified();if(age>6*36e5||age<0)runOnUiThread(()->view.postDelayed(()->refresh(s),60000));
    }else{
     s.load();show(s);if(s.portal&&s.identity!=null)s.save(lists());
     android.util.Log.i("ADOM","opened with a full download in "+(android.os.SystemClock.elapsedRealtime()-t0)+" ms");
    }
   }catch(Exception e){if(fast)runOnUiThread(()->{if(source==s)run("offline()");});problem(s,e,true);}
  });
 }
 /** Downloads a new channel list for next time, but never while something is playing. */
 private void refresh(Source s){
  if(source!=s||isFinishing())return;
  if(Player.now!=null||away){view.postDelayed(()->refresh(s),300000);return;}
  side.execute(()->{try{Source t=s.twin();t.loadLists();if(source==s&&t.paths.size()>s.paths.size()/2)t.save(lists());}catch(Exception e){}});
 }
 private void launch(Source s,String[] what){runOnUiThread(()->{
  if(source!=s)return;working=false;run("busy('')");
  if(!hasWindowFocus()||isFinishing())return;
  stream=what;away=true;startActivity(new Intent(this,Player.class));
 });}
 private void guide(int id,int index){
  Source s=source;if(s==null)return;
  pool.execute(()->{
   String data="[]";try{data=s.guide(index).toString();}catch(Exception e){}
   String js="epgReply("+id+","+data+")";runOnUiThread(()->{if(source==s)run(js);});
  });
 }
 private void library(int id,String ask){
  Source s=source;if(s==null)return;boolean chosen=chosen();
  pool.execute(()->{
   String data="null",err="";
   try{
    JSONObject q=new JSONObject(ask),r=ask(s,chosen,()->s.library(q));org.json.JSONArray a=r.getJSONArray("items");
    for(int i=0;i<a.length();i++){String p=a.getJSONObject(i).optString("p");if(!p.isEmpty())pictures.add(p);}
    data=r.toString();
   }catch(Exception e){err=e instanceof Source.Problem?e.getMessage():"Couldn’t load this. Check the network connection.";}
   String js="vodReply("+id+","+data+","+JSONObject.quote(err)+")";
   runOnUiThread(()->{if(source==s)run(js);});
  });
 }

 private void transfer(){
  if(working||source!=null||!hasWindowFocus())return;
  EditText input=new EditText(this);input.setSingleLine(true);input.setHint("One-time transfer code");input.setSaveEnabled(false);
  input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);input.setShowSoftInputOnFocus(false);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Transfer from Mac").setView(input).setMessage("Import a local copy of New without connecting to your provider.")
   .setNegativeButton("Cancel",null).setPositiveButton("Import",null).create();
  d.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);d.show();
  View.OnClickListener action=v->{
   String code=input.getText().toString();if(!code.matches("[a-f0-9]{32}"))return;
   input.getText().clear();d.dismiss();working=true;run("busy('Saving your profile…')");
   pool.execute(()->{
    try{
     Source local=new Source("http://127.0.0.1:18642/"+code,"",false);
     String data=local.read(local.address);Vault.decode(data);Vault.put(this,data);lists().delete();Vault.read(this);
     runOnUiThread(()->{working=false;run("busy('');landing()");});
    }catch(Exception e){runOnUiThread(()->{working=false;run("notice('Transfer did not complete. Check the Mac connection.')");});}
   });
  };
  d.getButton(-1).setOnClickListener(action);
  input.setOnEditorActionListener((v,id,k)->{if(k==null||k.getAction()==0)action.onClick(v);return true;});
  input.requestFocus();
 }
 private void checkRoute(){
  if(working||source!=null||!hasWindowFocus()||!Vault.prefs(this).contains("enc"))return;
  working=true;run("busy('Checking the portal address without signing in…')");
  pool.execute(()->{
   String message;
   try{
    Source s=Vault.read(this);java.net.URL root=s.root;
    if(root==null)throw new java.io.IOException();
    java.net.HttpURLConnection c=(java.net.HttpURLConnection)root.openConnection();
    c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setConnectTimeout(7000);c.setReadTimeout(7000);
    c.setRequestProperty("User-Agent","ADOM TV/2.0");
    try{
     int code=c.getResponseCode();
     String next=c.getHeaderField("Location");
     if(code>=300&&code<400&&next!=null){
      java.net.URL dest=new java.net.URL(root,next);
      String path=dest.getPath().toLowerCase(java.util.Locale.ROOT);
      String type=path.endsWith("/c/")||path.endsWith("/c")?"MAG web portal":path.endsWith("/portal.php")||path.endsWith("/server/load.php")?"Portal service":"Unconfirmed";
      message="Saved host   "+root.getHost()+"\nRedirect host   "+dest.getHost()+"\nDestination   "+dest.getProtocol().toUpperCase(java.util.Locale.ROOT)+"   ·   "+type+"\n\nNo device identity sent. The redirect was not followed.";
     }else message="Saved host   "+root.getHost()+"\nNo redirect returned for the portal homepage. No sign-in attempted.";
    }finally{c.disconnect();}
   }catch(Exception ex){message="Couldn’t check the saved address. No sign-in attempted.";}
   final String result=message;
   runOnUiThread(()->{
    working=false;run("busy('')");if(!hasWindowFocus()||isFinishing())return;
    AlertDialog d=new AlertDialog.Builder(Shortcut.this).setTitle("Portal address check").setMessage(result).setPositiveButton("Close",null).create();
    d.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);d.show();
   });
  });
 }
 public final class Remote{
  @JavascriptInterface public void checkAddress(){runOnUiThread(()->checkRoute());}

  @JavascriptInterface public boolean saved(){return Vault.prefs(Shortcut.this).contains("enc");}
  @JavascriptInterface public void pair(){runOnUiThread(()->transfer());}
  @JavascriptInterface public void openSaved(boolean fresh){runOnUiThread(()->{
   if(working||source!=null||!hasWindowFocus())return;
   try{tmdbKey=Vault.extra(Shortcut.this,"tmdb");connect(Vault.read(Shortcut.this),!fresh);}catch(Exception e){run("notice('Transfer this profile again.')");}
  });}
  @JavascriptInterface public void forget(){runOnUiThread(()->new AlertDialog.Builder(Shortcut.this).setTitle("Remove New from ADOM TV?").setMessage("This erases only the local copy inside ADOM TV.")
   .setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,i)->{Vault.prefs(Shortcut.this).edit().clear().apply();lists().delete();run("landing()");}).show());}

  @JavascriptInterface public void setup(boolean portal){runOnUiThread(()->openForm(portal));}
  @JavascriptInterface public void start(String ask){runOnUiThread(()->begin(ask));}
  @JavascriptInterface public void swap(String ask){runOnUiThread(()->{Player p=Player.now;if(p!=null)try{p.swap(Shortcut.this,new JSONObject(ask));}catch(Exception e){p.fail("");}});}
  @JavascriptInterface public void fail(String msg){runOnUiThread(()->{if(Player.now!=null)Player.now.fail(msg);});}
  @JavascriptInterface public void upNext(String name){runOnUiThread(()->{if(Player.now!=null)Player.now.next=name;});}
  @JavascriptInterface public String logos(){try(InputStream in=getAssets().open("logos/index.json");ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");}catch(Exception e){return "{}";}}
  @JavascriptInterface public void rate(int id,String title,String year,boolean series){runOnUiThread(()->score(id,title,year,series));}
  @JavascriptInterface public void origin(int id,String title,String year,boolean series){runOnUiThread(()->Shortcut.this.origin(id,title,year,series));}
  @JavascriptInterface public void allow(String url){if(url.matches("https?://[^@\\s]{4,900}"))pictures.add(url);}
  @JavascriptInterface public void epg(int id,int index){guide(id,index);}
  @JavascriptInterface public void vod(int id,String ask){library(id,ask);}
  @JavascriptInterface public void disconnect(){runOnUiThread(()->drop());}
  @JavascriptInterface public void leave(){runOnUiThread(()->finish());}
 }
 @Override public boolean dispatchKeyEvent(KeyEvent e){
  pressed=android.os.SystemClock.elapsedRealtime();
  if(!ready)return super.dispatchKeyEvent(e);
  String key="";
  switch(e.getKeyCode()){
   case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: key="OK";break;
   case KeyEvent.KEYCODE_DPAD_UP:key="ArrowUp";break;
   case KeyEvent.KEYCODE_DPAD_DOWN:key="ArrowDown";break;
   case KeyEvent.KEYCODE_DPAD_LEFT:key="ArrowLeft";break;
   case KeyEvent.KEYCODE_DPAD_RIGHT:key="ArrowRight";break;
   case KeyEvent.KEYCODE_BACK:key="Back";break;
   case KeyEvent.KEYCODE_MENU:key="Menu";break;
   default:return super.dispatchKeyEvent(e);
  }
  if(e.getAction()==KeyEvent.ACTION_DOWN && (e.getRepeatCount()==0||key.startsWith("Arrow")&&e.getRepeatCount()%3==0))run("window.tvKey && tvKey('"+key+"')");
  return true;
 }
 @Override public void onBackPressed(){if(ready)run("tvKey('Back')");else super.onBackPressed();}
 @Override public void onResume(){super.onResume();fullscreen();if(view!=null)view.onResume();boolean back=away;away=false;run(back?"returned()":"resumed()");}
 @Override public void onPause(){if(view!=null)view.onPause();super.onPause();}
 @Override public void onDestroy(){if(host==this)host=null;ready=false;drop();pool.shutdownNow();side.shutdownNow();if(view!=null){view.removeJavascriptInterface("TVRemote");view.destroy();}super.onDestroy();}
}
