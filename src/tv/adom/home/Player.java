package tv.adom.home;
import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
/** Full-screen playback with a small overlay: title, progress and time for movies, title only for live TV. */
public final class Player extends Activity {
 static final int GOLD=0xffffc94d;
 VideoView screen;LinearLayout panel;TextView title,sub,time,status;ProgressBar bar;
 final Handler timer=new Handler(Looper.getMainLooper()),ui=new Handler(Looper.getMainLooper());
 boolean ready=false,failed=false,live=true;int target=-1;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 TextView label(int size,int color,boolean bold){TextView t=new TextView(this);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);t.setSingleLine(true);t.setEllipsize(android.text.TextUtils.TruncateAt.END);return t;}
 void info(String msg){status.setText(msg);status.setVisibility(View.VISIBLE);}
 static Player now;
 int from=0,token=0,ticks=0,autos=0;boolean alts=false,cancelled=false,leaving=false;String next="";TextView nextBox;
 /** A live channel first tries its other versions. The interface answers with swap() or fail(). */
 void error(){
  if(failed)return;failed=true;ready=false;timer.removeCallbacksAndMessages(null);screen.stopPlayback();
  if(live&&alts){info("Trying another version of this channel…");panel.setVisibility(View.VISIBLE);Shortcut.tell("failed()");return;}
  fail("");
 }
 void fail(String msg){
  failed=true;ready=false;timer.removeCallbacksAndMessages(null);screen.stopPlayback();nextBox.setVisibility(View.GONE);panel.setVisibility(View.VISIBLE);
  info(!msg.isEmpty()?msg:live?"This channel isn’t working right now. Press Up or Down for another channel, or Back.":"This video couldn’t play. Press Back to choose something else.");
 }
 /** Change what is playing without leaving the player. The link is fetched after a short pause so quick presses don't pile up. */
 void swap(Shortcut host,org.json.JSONObject o){
  final int mine=++token;timer.removeCallbacksAndMessages(null);screen.stopPlayback();ready=false;failed=false;target=-1;cancelled=false;next="";nextBox.setVisibility(View.GONE);
  live=o.optBoolean("live");from=o.optInt("from");alts=o.optBoolean("alts");title.setText(o.optString("t"));sub.setText(o.optString("sub"));info("Opening…");panel.setVisibility(View.VISIBLE);refresh();
  timer.postDelayed(()->host.link(o,(url,err)->{
   if(mine!=token||leaving)return;
   if(url!=null)open(url);else if(live&&alts)error();else fail(err);
  }),o.optInt("wait"));
 }
 void open(String url){timer.removeCallbacksAndMessages(null);timer.postDelayed(this::error,live&&alts?18000:30000);try{screen.setVideoURI(Uri.parse(url));screen.requestFocus();}catch(Exception e){error();}}
 final Runnable stall=()->{if(live&&alts&&!failed)error();};
 /** Once a second: save the position now and then, and offer the next episode near the end. */
 final Runnable watch=new Runnable(){public void run(){
  ui.postDelayed(this,1000);if(live||!ready||failed)return;
  int d=screen.getDuration(),p=target>=0?target:screen.getCurrentPosition();if(d<=0)return;
  if(++ticks%15==0&&screen.isPlaying())Shortcut.tell("progress("+p/1000+","+d/1000+")");
  int left=(d-p)/1000;boolean offer=!next.isEmpty()&&!cancelled&&d>180000&&left<=20;
  if(offer)nextBox.setText("▶  Next episode"+(autos<4?"  "+Math.max(0,left):""));
  nextBox.setVisibility(offer?View.VISIBLE:View.GONE);lift();
 }};
 /** The button sits in the bottom corner, and moves above the title and progress bar while those are showing. */
 void lift(){nextBox.setTranslationY(panel.getVisibility()==View.VISIBLE?-Math.max(0,panel.getHeight()-dp(70)):0);}
 void goNext(){int n=autos;report();nextBox.setVisibility(View.GONE);ready=false;screen.stopPlayback();next="";autos=n;info("Opening the next episode…");panel.setVisibility(View.VISIBLE);timer.removeCallbacksAndMessages(null);timer.postDelayed(()->fail(""),40000);Shortcut.tell("goNext()");}
 static String clock(int ms){int s=Math.max(0,ms/1000);return s>=3600?String.format(java.util.Locale.US,"%d:%02d:%02d",s/3600,s/60%60,s%60):String.format(java.util.Locale.US,"%d:%02d",s/60,s%60);}
 void refresh(){
  int d=ready?screen.getDuration():0;
  if(live||d<=0){bar.setVisibility(View.GONE);time.setText(live?"LIVE":"");return;}
  int p=target>=0?target:screen.getCurrentPosition();
  bar.setVisibility(View.VISIBLE);bar.setProgress((int)(1000L*p/d));time.setText(clock(p)+" / "+clock(d));
 }
 final Runnable tick=new Runnable(){public void run(){refresh();if(panel.getVisibility()==View.VISIBLE)ui.postDelayed(this,500);}};
 final Runnable hide=()->{if(ready&&!failed&&screen.isPlaying()){panel.setVisibility(View.GONE);lift();}};
 void showPanel(){panel.setVisibility(View.VISIBLE);panel.post(this::lift);ui.removeCallbacks(tick);ui.removeCallbacks(hide);ui.post(tick);ui.postDelayed(hide,4000);}
 final Runnable seek=()->{if(target>=0&&ready){screen.seekTo(target);target=-1;}};
 @Override protected void onCreate(Bundle saved){
  super.onCreate(saved);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
  FrameLayout box=new FrameLayout(this);box.setBackgroundColor(Color.BLACK);screen=new VideoView(this);
  box.addView(screen,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
  panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(48),dp(70),dp(48),dp(34));
  panel.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,new int[]{0xf0000000,0xa0000000,0}));
  title=label(28,Color.WHITE,true);sub=label(19,0xffd3d5dc,false);status=label(19,GOLD,false);time=label(18,GOLD,true);
  bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(1000);bar.setProgressTintList(ColorStateList.valueOf(GOLD));bar.setProgressBackgroundTintList(ColorStateList.valueOf(0x66ffffff));
  panel.addView(title);panel.addView(sub);panel.addView(status);panel.addView(bar,new LinearLayout.LayoutParams(-1,dp(16)));panel.addView(time);
  box.addView(panel,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
  nextBox=new TextView(this);nextBox.setTextSize(14);nextBox.setTextColor(0xff111111);nextBox.setTypeface(Typeface.DEFAULT_BOLD);nextBox.setSingleLine(true);nextBox.setEllipsize(android.text.TextUtils.TruncateAt.END);nextBox.setPadding(dp(14),dp(7),dp(14),dp(7));nextBox.setVisibility(View.GONE);
  GradientDrawable pill=new GradientDrawable();pill.setColor(0xfff5f3ee);pill.setCornerRadius(dp(8));pill.setStroke(dp(2),GOLD);nextBox.setBackground(pill);
  FrameLayout.LayoutParams at=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.RIGHT);at.setMargins(0,0,dp(36),dp(26));box.addView(nextBox,at);setContentView(box);
  String[] what=Shortcut.takeStream();if(what==null){finish();return;}
  title.setText(what[1]);sub.setText(what[2]);live=!"vod".equals(what[3]);from=Integer.parseInt(what[4]);alts="1".equals(what[5]);now=this;ui.postDelayed(watch,1000);Shortcut.tell("started()");
  bar.setVisibility(View.GONE);info("Opening…");
  screen.setOnErrorListener((mp,a,b)->{error();return true;});
  screen.setOnCompletionListener(mp->{if(!failed){if(!live&&!next.isEmpty()&&!cancelled&&autos<4){autos++;done=true;goNext();done=false;return;}done=true;report();ready=false;finish();}});
  screen.setOnInfoListener((mp,a,b)->{
   if(a==android.media.MediaPlayer.MEDIA_INFO_BUFFERING_START){info("Buffering…");showPanel();timer.postDelayed(stall,15000);}
   else if(a==android.media.MediaPlayer.MEDIA_INFO_BUFFERING_END){timer.removeCallbacks(stall);status.setVisibility(View.GONE);}
   return false;});
  screen.setOnPreparedListener(mp->{if(!failed){ready=true;timer.removeCallbacksAndMessages(null);status.setVisibility(View.GONE);if(!live&&from>0&&from*1000L<mp.getDuration()-10000L)screen.seekTo(from*1000);screen.start();showPanel();Shortcut.tell("worked()");}});
  open(what[0]);
 }
 void skip(int ms){
  int d=screen.getDuration();if(live||d<=0){showPanel();return;}
  target=Math.max(0,Math.min(d-3000,(target>=0?target:screen.getCurrentPosition())+ms));
  showPanel();ui.removeCallbacks(seek);ui.postDelayed(seek,450);
 }
 @Override public boolean dispatchKeyEvent(KeyEvent e){
  int k=e.getKeyCode();boolean down=e.getAction()==KeyEvent.ACTION_DOWN;if(down)autos=0;boolean offer=nextBox!=null&&nextBox.getVisibility()==View.VISIBLE;
  if(offer&&down&&e.getRepeatCount()==0){
   if(k==KeyEvent.KEYCODE_BACK){cancelled=true;nextBox.setVisibility(View.GONE);swallow=true;return true;}
   if(k==23||k==66||k==87){swallow=true;goNext();return true;}
  }
  if(!down&&swallow){swallow=false;return true;}
  if(live&&(k==19||k==20||k==166||k==167||k==92||k==93)){if(down&&e.getRepeatCount()==0){showPanel();Shortcut.tell("zap("+(k==19||k==166||k==92?1:-1)+")");}return true;}
  if(k==KeyEvent.KEYCODE_BACK||k==KeyEvent.KEYCODE_MEDIA_STOP){if(down)finish();return true;}
  if(k==23||k==66||k==85||k==126||k==127){
   if(ready&&!failed&&down&&e.getRepeatCount()==0){
    if(k==127||(k!=126&&screen.isPlaying())){screen.pause();info("Paused. Press OK to resume.");showPanel();}
    else{screen.start();status.setVisibility(View.GONE);showPanel();}
   }return true;
  }
  if(k==21||k==22||k==89||k==90){
   if(ready&&!failed&&down){int step=e.getRepeatCount()>8?60000:(k==89||k==90)?30000:10000;skip(k==21||k==89?-step:step);}
   return true;
  }
  if(k==19||k==20||k==82){if(down&&ready&&!failed)showPanel();return true;}
  return super.dispatchKeyEvent(e);
 }
 boolean done=false,swallow=false;
 void report(){if(!live&&ready&&!failed){int d=screen.getDuration()/1000;Shortcut.tell("watched("+(done?d:(target>=0?target:screen.getCurrentPosition())/1000)+","+d+")");}}
 @Override public void onPause(){report();leaving=true;token++;if(now==this)now=null;timer.removeCallbacksAndMessages(null);ui.removeCallbacksAndMessages(null);screen.stopPlayback();super.onPause();if(!isFinishing())finish();}
}
