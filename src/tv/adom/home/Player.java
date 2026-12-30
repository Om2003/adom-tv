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
 void error(){if(failed)return;failed=true;timer.removeCallbacksAndMessages(null);screen.stopPlayback();panel.setVisibility(View.VISIBLE);info("This stream couldn’t play. Press Back to choose something else.");}
 static String clock(int ms){int s=Math.max(0,ms/1000);return s>=3600?String.format(java.util.Locale.US,"%d:%02d:%02d",s/3600,s/60%60,s%60):String.format(java.util.Locale.US,"%d:%02d",s/60,s%60);}
 void refresh(){
  int d=ready?screen.getDuration():0;
  if(live||d<=0){bar.setVisibility(View.GONE);time.setText(live?"LIVE":"");return;}
  int p=target>=0?target:screen.getCurrentPosition();
  bar.setVisibility(View.VISIBLE);bar.setProgress((int)(1000L*p/d));time.setText(clock(p)+" / "+clock(d));
 }
 final Runnable tick=new Runnable(){public void run(){refresh();if(panel.getVisibility()==View.VISIBLE)ui.postDelayed(this,500);}};
 final Runnable hide=()->{if(ready&&!failed&&screen.isPlaying())panel.setVisibility(View.GONE);};
 void showPanel(){panel.setVisibility(View.VISIBLE);ui.removeCallbacks(tick);ui.removeCallbacks(hide);ui.post(tick);ui.postDelayed(hide,4000);}
 final Runnable seek=()->{if(target>=0&&ready){screen.seekTo(target);target=-1;}};
 @Override protected void onCreate(Bundle saved){
  super.onCreate(saved);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
  FrameLayout box=new FrameLayout(this);box.setBackgroundColor(Color.BLACK);screen=new VideoView(this);
  box.addView(screen,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
  panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(48),dp(70),dp(48),dp(34));
  panel.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,new int[]{0xf0000000,0xa0000000,0}));
  title=label(26,Color.WHITE,true);sub=label(15,0xffc3c5cc,false);status=label(16,GOLD,false);time=label(15,GOLD,true);
  bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(1000);bar.setProgressTintList(ColorStateList.valueOf(GOLD));bar.setProgressBackgroundTintList(ColorStateList.valueOf(0x66ffffff));
  panel.addView(title);panel.addView(sub);panel.addView(status);panel.addView(bar,new LinearLayout.LayoutParams(-1,dp(16)));panel.addView(time);
  box.addView(panel,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));setContentView(box);
  String[] what=Shortcut.takeStream();if(what==null){finish();return;}
  title.setText(what[1]);sub.setText(what[2]);live=!"vod".equals(what[3]);
  bar.setVisibility(View.GONE);info("Opening…");
  screen.setOnErrorListener((mp,a,b)->{error();return true;});
  screen.setOnCompletionListener(mp->{if(!failed){if(!live)Shortcut.watched(1,1);ready=false;finish();}});
  screen.setOnInfoListener((mp,a,b)->{
   if(a==android.media.MediaPlayer.MEDIA_INFO_BUFFERING_START){info("Buffering…");showPanel();}
   else if(a==android.media.MediaPlayer.MEDIA_INFO_BUFFERING_END){status.setVisibility(View.GONE);}
   return false;});
  screen.setOnPreparedListener(mp->{if(!failed){ready=true;timer.removeCallbacksAndMessages(null);status.setVisibility(View.GONE);screen.start();showPanel();}});
  timer.postDelayed(this::error,30000);
  try{screen.setVideoURI(Uri.parse(what[0]));screen.requestFocus();}catch(Exception e){error();}
 }
 void skip(int ms){
  int d=screen.getDuration();if(live||d<=0){showPanel();return;}
  target=Math.max(0,Math.min(d-3000,(target>=0?target:screen.getCurrentPosition())+ms));
  showPanel();ui.removeCallbacks(seek);ui.postDelayed(seek,450);
 }
 @Override public boolean dispatchKeyEvent(KeyEvent e){
  int k=e.getKeyCode();boolean down=e.getAction()==KeyEvent.ACTION_DOWN;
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
 void report(){if(!live&&ready&&!failed)Shortcut.watched(screen.getCurrentPosition()/1000,screen.getDuration()/1000);}
 @Override public void onPause(){report();timer.removeCallbacksAndMessages(null);ui.removeCallbacksAndMessages(null);screen.stopPlayback();super.onPause();if(!isFinishing())finish();}
}
