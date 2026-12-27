package local.drive.dashboard;
import android.media.session.MediaController;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.location.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.net.*;
import org.json.*;

public class Home extends Activity implements LocationListener {
 SharedPreferences p; AudioManager audio; LocationManager gps; Handler h=new Handler();
 LinearLayout base,side; TextView weather,route,song,level,stats,play;
 Dial dial; int fg,bg,page,unit,volMax; boolean live,busy,tracking;
 MediaController player; Location last; long fix,attempt; float speed=-1;
 static final int MUSIC=AudioManager.STREAM_MUSIC;
 public void onCreate(Bundle b){
  super.onCreate(b);p=getSharedPreferences("dashboard",0);
  audio=getSystemService(AudioManager.class);gps=getSystemService(LocationManager.class);
  volMax=Math.max(1,audio.getStreamMaxVolume(MUSIC));setVolumeControlStream(MUSIC);
  base=new LinearLayout(this);setContentView(base);
  base.post(()->{unit=Math.max(10,Math.min(base.getWidth()/52,base.getHeight()/29));layout();});
 }
 boolean flag(String k){return p.getBoolean(k,false);}
 void flip(String k){p.edit().putBoolean(k,!flag(k)).apply();layout();}
 void toast(String t){Toast.makeText(this,t,Toast.LENGTH_SHORT).show();}
 void start(Intent i){try{startActivity(i);}catch(Exception e){toast("Unavailable on this unit");}}
 LinearLayout row(LinearLayout parent,float weight,boolean vertical){
  LinearLayout l=new LinearLayout(this);l.setOrientation(vertical?1:0);add(parent,l,weight);return l;
 }
 void add(LinearLayout parent,View v,float weight){
  boolean col=parent.getOrientation()==1;
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(col?-1:0,col?0:-1,weight);
  int m=Math.max(2,unit/5);lp.setMargins(m,m,m,m);parent.addView(v,lp);
 }
 TextView label(LinearLayout parent,String text,float weight,float size,Runnable click){
  TextView t=new TextView(this);t.setGravity(Gravity.CENTER);t.setTextColor(fg);t.setText(text);
  t.setTextSize(0,size*unit);t.setIncludeFontPadding(false);t.setMaxLines(2);t.setEllipsize(android.text.TextUtils.TruncateAt.END);
  if(click!=null){
   GradientDrawable g=new GradientDrawable();g.setStroke(Math.max(1,unit/12),fg);g.setCornerRadius(unit*.75f);g.setColor(bg);
   t.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(fg),g,null));
   t.setOnClickListener(v->click.run());t.setFocusable(true);
  }
  add(parent,t,weight);return t;
 }
 void layout(){
  if(unit==0)return;
  fg=flag("day")?Color.BLACK:Color.WHITE;bg=~fg|0xff000000;
  base.removeAllViews();base.setBackgroundColor(bg);base.setOrientation(1);
  LinearLayout top=row(base,3,false);
  weather=label(top,"Weather",1,1,this::weatherPrompt);
  TextClock clock=new TextClock(this);clock.setTextColor(fg);clock.setGravity(17);clock.setTextSize(0,unit*1.25f);add(top,clock,1);
  label(top,"Settings",1,1.1f,()->panel(page==1?0:1));label(top,"Trip",1,1.1f,()->panel(page==2?0:2));
  LinearLayout main=row(base,21,false),left=row(main,1,true);
  dial=new Dial();add(left,dial,5);
  LinearLayout r=row(left,1,false);
  label(r,"−",1,2,()->change(-1));level=label(r,"",1.5f,1.15f,this::mute);label(r,"+",1,2,()->change(1));
  side=row(main,1,true);panel(page);
  LinearLayout dock=row(base,4.5f,false);
  for(int i=0;i<4;i++){
   final int slot=i;ComponentName c=pin(i);String title="+ Pin";
   try{if(c!=null)title=getPackageManager().getActivityInfo(c,0).loadLabel(getPackageManager()).toString();}catch(Exception e){c=null;}
   final ComponentName app=c;
   TextView t=label(dock,title,1,1,()->{if(app==null)apps(slot);else launch(app);});
   icon(t,title);t.setMaxLines(1);t.setOnLongClickListener(v->{apps(slot);return true;});
  }
  icon(label(dock,"Apps",1,1.1f,()->apps(-1)),"Apps");update();
 }
 ComponentName pin(int i){return ComponentName.unflattenFromString(p.getString("pin"+i,""));}
 void icon(TextView t,String name){
  String text=name.toLowerCase(Locale.ROOT);
  String id=text.equals("+ pin")?"pin":text.equals("apps")?"apps":
   text.matches(".*(nav|map|waze|igo).*")?"maps":text.contains("radio")?"radio":
   text.matches(".*(music|spotify|audio|podcast).*")?"music":text.matches(".*(phone|bluetooth|dial).*")?"phone":
   text.matches(".*(video|youtube|vlc).*")?"video":text.contains("settings")?"settings":"generic";
  Drawable d=getDrawable(getResources().getIdentifier(id,"drawable",getPackageName())).mutate();
  int size=unit*2;d.setBounds(0,0,size,size);d.setTint(fg);t.setCompoundDrawables(null,d,null,null);
  t.setCompoundDrawablePadding(unit/5);
 }
 void launch(ComponentName c){start(Intent.makeMainActivity(c));}
 void apps(int slot){
  PackageManager pm=getPackageManager();
  List<ResolveInfo> list=new ArrayList<>(pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0));
  list.removeIf(r->r.activityInfo.packageName.equals(getPackageName()));list.sort(new ResolveInfo.DisplayNameComparator(pm));
  ArrayList<String> titles=new ArrayList<>();for(ResolveInfo r:list)titles.add(r.loadLabel(pm).toString());
  if(slot>=0)titles.add("Clear slot");
  new AlertDialog.Builder(this).setTitle(slot<0?"Apps":"Pin an app").setItems(titles.toArray(new String[0]),(d,i)->{
   ComponentName c=null;if(i<list.size()){ActivityInfo a=list.get(i).activityInfo;c=new ComponentName(a.packageName,a.name);}
   if(slot<0)launch(c);else{p.edit().putString("pin"+slot,c==null?"":c.flattenToString()).apply();layout();}
  }).show();
 }
 void button(LinearLayout l,String t,Runnable action){label(l,t,1,1,action);}
 boolean permitted(){return checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==0;}
 void locate(){
  if(!permitted())requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION},42);
  else start(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
 }
 public void onRequestPermissionsResult(int n,String[] a,int[] r){listen();layout();}
 void panel(int n){
  page=n;side.removeAllViews();stats=route=song=play=null;
  if(n==1){
   LinearLayout r=row(side,1,false);button(r,flag("day")?"Dark mode":"Light mode",()->flip("day"));button(r,"Mute / restore",this::mute);
   r=row(side,1,false);button(r,"Wi-Fi",()->start(new Intent(Settings.ACTION_WIFI_SETTINGS)));button(r,"Bluetooth",()->start(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
   r=row(side,1,false);button(r,"GPS",this::locate);button(r,"Media & route",this::access);
   r=row(side,1,false);button(r,flag("km")?"Use mph":"Use km/h",()->flip("km"));button(r,"Home app",()->start(new Intent(Settings.ACTION_HOME_SETTINGS)));
   r=row(side,1,false);button(r,"Brightness",()->start(new Intent(Settings.ACTION_DISPLAY_SETTINGS)));button(r,"Android settings",()->start(new Intent(Settings.ACTION_SETTINGS)));
  }else if(n==2){
   label(side,"GPS TRIP  /  DASHBOARD OPEN",1,.92f,null);
   stats=label(side,"",3,1.28f,null);stats.setMaxLines(4);
   button(side,"Reset trip",()->new AlertDialog.Builder(this).setMessage("Clear this trip?").setPositiveButton("Reset",(d,i)->{last=null;p.edit().remove("meters").remove("seconds").remove("top").apply();update();}).setNegativeButton("Cancel",null).show());
  }else{
   route=label(side,"",2,1.42f,()->{
    if(Listener.open!=null)try{Listener.open.send();return;}catch(Exception ignored){}
    Intent maps=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MAPS);
    if(maps.resolveActivity(getPackageManager())!=null)start(maps);else apps(-1);
   });
   song=label(side,"",2,1.28f,()->{if(player==null)access();else try{player.getSessionActivity().send();}catch(Exception e){apps(-1);}});
   LinearLayout controls=row(side,1,false);button(controls,"|◀",()->control(-1));play=label(controls,"▶",1,1.55f,()->control(0));button(controls,"▶|",()->control(1));
  }
  if(n!=0)button(side,"Back to dashboard",()->panel(0));update();
 }
 void access(){new AlertDialog.Builder(this).setMessage("Android notification access allows reading all notifications. This app uses active media sessions and navigation notifications locally. Some players and navigation apps may not share details.").setPositiveButton("Open settings",(d,i)->start(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))).setNegativeButton("Cancel",null).show();}
 boolean playing(MediaController c){PlaybackState st=c.getPlaybackState();return st!=null&&st.getState()==PlaybackState.STATE_PLAYING;}
 void media(){
  player=null;String info="Connect media";boolean on=false;
  try{
   for(MediaController c:getSystemService(MediaSessionManager.class).getActiveSessions(new ComponentName(this,Listener.class))){
    if(player==null)player=c;if(playing(c)){player=c;break;}
   }
   info="No active media";
   if(player!=null){on=playing(player);MediaMetadata m=player.getMetadata();info=player.getPackageName();
    if(m!=null){MediaDescription d=m.getDescription();if(d.getTitle()!=null)info=d.getTitle()+(d.getSubtitle()==null?"":"\n"+d.getSubtitle());}}
  }catch(RuntimeException ignored){}
  song.setText(info);play.setText(on?"Ⅱ":"▶");
 }
 void control(int i){
  if(player==null){if(song.getText().toString().startsWith("No active"))toast("Start playback in a media app first");else access();return;}
  try{MediaController.TransportControls t=player.getTransportControls();if(i<0)t.skipToPrevious();else if(i>0)t.skipToNext();else if(playing(player))t.pause();else t.play();}catch(Exception e){toast("Player unavailable");}
 }
 void change(int delta){set(audio.getStreamVolume(MUSIC)+delta);}
 void set(int value){
  if(audio.isVolumeFixed()){toast("Use the head unit volume controls");return;}
  try{audio.setStreamVolume(MUSIC,Math.min(volMax,Math.max(0,value)),0);}catch(Exception e){toast("Volume unavailable");}volume();
 }
 void mute(){try{audio.adjustStreamVolume(MUSIC,AudioManager.ADJUST_TOGGLE_MUTE,0);}catch(Exception e){toast("Mute unavailable");}volume();}
 void volume(){level.setText(audio.isStreamMute(MUSIC)?"Muted":"VOL  "+audio.getStreamVolume(MUSIC));dial.invalidate();}
 class Dial extends View {
  Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);float angle,value;
  Dial(){super(Home.this);setContentDescription("Media volume ring. Tap speed for GPS settings.");setOnClickListener(v->locate());}
  protected void onDraw(Canvas c){
   float r=Math.min(getWidth()*.44f,getHeight()*.5f);c.translate(getWidth()/2f,getHeight()*.565f);
   ink.setColor(fg);ink.setStyle(Paint.Style.STROKE);ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeWidth(r*.018f);
   c.save();c.rotate(135);for(int i=0;i<=54;i++){c.drawLine(r*.96f,0,r*1.04f,0,ink);c.rotate(5);}c.restore();
   ink.setStrokeWidth(r*.12f);c.drawArc(-r,-r,r,r,135,270f*audio.getStreamVolume(MUSIC)/volMax,false,ink);
   ink.setStyle(Paint.Style.FILL);ink.setTextAlign(Paint.Align.CENTER);ink.setTextSize(r*.15f);
   c.drawText(flag("km")?"KM/H":"MPH",0,-r*.39f,ink);
   ink.setTextSize(r*.81f);ink.setFakeBoldText(true);c.drawText(speed<0?"—":""+convert(speed),0,r*.31f,ink);ink.setFakeBoldText(false);
   if(speed<0){ink.setTextSize(r*.13f);c.drawText(permitted()?"Waiting for GPS":"Enable GPS",0,r*.57f,ink);}
  }
  boolean ring;
  public boolean onTouchEvent(MotionEvent e){
   float x=e.getX()-getWidth()/2f,y=e.getY()-getHeight()*.565f,t=(float)Math.atan2(y,x);
   if(e.getAction()==0){ring=Math.hypot(x,y)>.7*Math.min(getWidth()*.44,getHeight()*.5);angle=t;value=audio.getStreamVolume(MUSIC);}
   if(!ring)return super.onTouchEvent(e);
   if(e.getAction()==2){float d=t-angle;angle=t;value=Math.max(0,Math.min(volMax,value+(float)Math.atan2(Math.sin(d),Math.cos(d))*volMax/4.712f));if(Math.round(value)!=audio.getStreamVolume(MUSIC))set(Math.round(value));}
   return true;
  }
 }
 long now(){return SystemClock.elapsedRealtime();}
 int convert(float ms){return Math.round(ms*(flag("km")?3.6f:2.236936f));}
 float pref(String k){return p.getFloat(k,0);}
 void listen(){
  if(live&&permitted()&&!tracking)try{gps.requestLocationUpdates("gps",1000,0,this);tracking=true;}catch(Exception e){toast("No GPS provider");}
 }
 public void onLocationChanged(Location l){
  if(!live||now()-l.getElapsedRealtimeNanos()/1000000>5000||l.getAccuracy()>60)return;
  speed=l.hasSpeed()?l.getSpeed():-1;fix=l.getElapsedRealtimeNanos()/1000000;
  if(speed>=0&&last!=null){
   float dt=(l.getElapsedRealtimeNanos()-last.getElapsedRealtimeNanos())/1e9f;
   if(dt>0&&dt<6){
    float distance=(speed+last.getSpeed())*.5f*dt;
    p.edit().putFloat("meters",pref("meters")+(distance>dt?distance:0)).putFloat("seconds",pref("seconds")+dt).putFloat("top",Math.max(pref("top"),speed)).apply();
   }
  }
  last=speed<0?null:l;
  if(flag("weather")&&System.currentTimeMillis()-p.getLong("stamp",0)>1800000&&(attempt==0||now()-attempt>300000)&&!busy)fetch(l);
 }
 public void onStatusChanged(String s,int i,Bundle b){}
 public void onProviderEnabled(String s){}
 public void onProviderDisabled(String s){speed=-1;last=null;}
 void weatherPrompt(){
  new AlertDialog.Builder(this).setTitle("Weather · Open-Meteo").setMessage(flag("weather")?"Temperature updates every 30 minutes with a GPS fix. Disable to clear the cache.":"Send approximate coordinates rounded to 0.1° to Open-Meteo for temperature? Requires GPS and internet.").setPositiveButton(flag("weather")?"Disable":"Enable",(d,i)->{
   p.edit().remove("stamp").remove("temp").apply();attempt=0;flip("weather");if(flag("weather")&&!permitted())locate();
  }).setNegativeButton("Cancel",null).show();
 }
 void fetch(Location l){
  attempt=now();busy=true;
  String url=String.format(Locale.US,"https://api.open-meteo.com/v1/forecast?latitude=%.1f&longitude=%.1f&current=temperature_2m",l.getLatitude(),l.getLongitude());
  new Thread(()->{
   HttpURLConnection c=null;
   try{
    c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(7000);c.setReadTimeout(7000);
    try(Scanner sc=new Scanner(c.getInputStream(),"UTF-8")){
     float temp=(float)new JSONObject(sc.useDelimiter("\\A").next()).getJSONObject("current").getDouble("temperature_2m");
     h.post(()->{if(flag("weather"))p.edit().putFloat("temp",temp).putLong("stamp",System.currentTimeMillis()).apply();});
    }
   }catch(Exception ignored){}finally{if(c!=null)c.disconnect();h.post(()->busy=false);}
  }).start();
 }
 void update(){
  if(dial==null)return;
  if(now()-fix>5000)speed=-1;
  volume();
  float temp=pref("temp");
  weather.setText(!flag("weather")?"Weather":!p.contains("stamp")?"Weather —":Math.round(flag("km")?temp:temp*1.8+32)+(flag("km")?"°C":"°F")+(System.currentTimeMillis()-p.getLong("stamp",0)>3600000?" · old":""));
  if(route!=null){route.setText(Listener.route.isEmpty()?"Open navigation":Listener.route);media();}
  if(stats!=null){
   float seconds=pref("seconds");int m=(int)seconds/60;
   stats.setText(String.format(Locale.US,"%.1f %s  ·  %dh %02dm\nAverage  %d %s\nTop  %d %s",pref("meters")/(flag("km")?1000:1609.344),flag("km")?"km":"mi",m/60,m%60,convert(pref("meters")/Math.max(1,seconds)),flag("km")?"km/h":"mph",convert(pref("top")),flag("km")?"km/h":"mph"));
  }
 }
 Runnable tick=new Runnable(){public void run(){if(live){update();h.postDelayed(this,1000);}}};
 protected void onResume(){super.onResume();live=true;listen();tick.run();}
 protected void onPause(){live=false;h.removeCallbacks(tick);if(tracking)try{gps.removeUpdates(this);}catch(Exception ignored){}tracking=false;last=null;speed=-1;player=null;super.onPause();}
 protected void onNewIntent(Intent i){super.onNewIntent(i);if(side!=null)panel(0);}
 public void onBackPressed(){if(page!=0)panel(0);else if(!getIntent().hasCategory(Intent.CATEGORY_HOME))super.onBackPressed();}
}
