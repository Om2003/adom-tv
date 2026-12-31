package tv.adom.home;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/** One explicitly selected source per connection. No endpoint probing or automatic retries. */
final class Source {
 static class Problem extends IOException {Problem(String s){super(s);}}
 static final int MAX=12000;
 static final Pattern HIDE=Pattern.compile("(?iu)\\b(?:xxx|adults|adult\\s+only|porn[a-z]*|erotic[a-z]*|sex|playboy|hustler|18\\s*plus)\\b|18\\s*\\+|🔞");
 static final Pattern SPORTS=Pattern.compile("(?i)\\b(?:sports?|espn[0-9]*|cricket|nba|nfl|ipl|willow|tsn[0-9]*|basketball|football)\\b");
 static final Pattern ATTR=Pattern.compile("([a-zA-Z-]+)=\"([^\"]*)\"");
 final JSONArray catalog=new JSONArray();
 final List<String> paths=new ArrayList<>();
 final boolean portal;
 String address; URL root; final String mac;
 String bearer="";
 volatile boolean cancelled;
 int replyCode=-1;
 String report="",reason="";
 volatile HttpURLConnection active;
 boolean legacy;
 /** Sign-in details recorded from the household's own player. Private: comes from Vault, never from the APK. */
 JSONObject identity;
 String random="";int notValid=0;
 static String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8").replace("+","%20");}
 void agent(HttpURLConnection c){c.setRequestProperty("User-Agent",portal&&identity!=null?identity.optString("agent"):"ADOM TV/2.0");}
 URL safe(String s)throws Exception{
  URL u=new URL(s);
  if(u.getHost().isEmpty()||u.getUserInfo()!=null||s.matches("(?s).*[,\\r\\n]\\s*\\r?\\n.*")||s.contains("\n")||s.contains("\r")||(!"https".equals(u.getProtocol())&&!("http".equals(u.getProtocol())&&(legacy||"127.0.0.1".equals(u.getHost())))))throw new Problem("Use a secure HTTPS address supplied by your provider.");
  return u;
 }
 Source(String url,String id,boolean portal)throws Exception{this(url,id,portal,false);}
 Source(String url,String id,boolean portal,boolean legacy)throws Exception{
  this.legacy=legacy;
  this.portal=portal;
  URL base=safe(url.trim()); mac=id.trim().toUpperCase(Locale.US);
  if(portal){
   if(!mac.matches("(?:[A-F0-9]{2}:){5}[A-F0-9]{2}"))throw new Problem("Check the provider-assigned MAC address.");
   if(base.getQuery()!=null||base.getRef()!=null)throw new Problem("Enter the portal address without extra parameters.");
   String p=base.toString().replaceFirst("/+$","").replaceFirst("/c$","");
   if(base.getPath().isEmpty()||base.getPath().equals("/"))root=base;
   address=p.endsWith(".php")?p:p+"/portal.php";
  }else address=base.toString();
 }
 void cancel(){cancelled=true;HttpURLConnection c=active;if(c!=null)c.disconnect();}
 URL sameSite(URL from,String where)throws Exception{
  if(where==null||where.trim().isEmpty())throw new Problem("The provider returned an incomplete redirect.");
  URL to=safe(new URL(from,where).toString());
  if(!from.getHost().equalsIgnoreCase(to.getHost()))throw new Problem("The portal redirects to another host. No identity was forwarded. Check the destination with your provider.");
  if("https".equals(from.getProtocol())&&!"https".equals(to.getProtocol()))throw new Problem("The portal switched to an insecure address. Connection stopped.");
  if(from.getPort()!=to.getPort()&&to.getPort()!=-1&&to.getPort()!=to.getDefaultPort())throw new Problem("The portal changed server ports. Check the destination first.");
  return to;
 }
 boolean approvedRoute(URL from,URL to)throws Exception{
  if(!legacy||!portal||root==null||!root.getHost().equalsIgnoreCase(from.getHost())||from.getPort()!=-1||to.getPort()!=-1||to.getUserInfo()!=null||to.getQuery()!=null||to.getRef()!=null||!to.getPath().matches("/?"))return false;
  byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(to.getHost().toLowerCase(Locale.ROOT).getBytes("UTF-8"));
  StringBuilder result=new StringBuilder();for(byte b:digest)result.append(String.format(Locale.ROOT,"%02x",b&255));
  return result.toString().equals("6966c00bf07737bc42f8202acc364709db70a039cefa3ebefcf439025f764549");
 }
 String endpoint(URL u)throws Exception{
  String path=u.getPath().replaceFirst("/+$","");
  if(path.endsWith("/c/index.html"))path=path.substring(0,path.length()-11);
  if(path.endsWith("/c"))path=path.substring(0,path.length()-2);
  if(path.endsWith("/stalker_portal")||path.endsWith("/ministra"))path+="/server/load.php";
  else if(path.isEmpty()||path.endsWith("/portal"))path+="/portal.php";
  if(!path.endsWith("/portal.php")&&!path.endsWith("/server/load.php"))throw new Problem("The provider returned a web page instead of a supported portal address.");
  return new URL(u.getProtocol(),u.getHost(),u.getPort(),path).toString();
 }
 void resolveHome()throws Exception{
  if(root==null)return;
  URL url=root;
  for(int i=0;i<5&&!cancelled;i++){
   HttpURLConnection c=(HttpURLConnection)url.openConnection();active=c;c.setUseCaches(false);c.setInstanceFollowRedirects(false);
   c.setConnectTimeout(7000);c.setReadTimeout(7000);agent(c);
   try{
    int code=c.getResponseCode();
    if(code>=300&&code<400){
     String loc=c.getHeaderField("Location");
     if(loc==null)throw new Problem("The provider returned no destination.");
     URL next=safe(new URL(url,loc).toString());
     if(i==0&&approvedRoute(url,next)){url=next;continue;}
     url=sameSite(url,loc);continue;
    }
    if(code!=200)throw new Problem("The portal homepage did not load. No sign-in was sent.");
    address=endpoint(url);return;
   }finally{c.disconnect();active=null;}
  }
  throw new Problem("The portal homepage redirected repeatedly. No sign-in was sent.");
 }
 String read(String url)throws Exception{return read(url,0);}
 String read(String url,int redirects)throws Exception{
  if(cancelled)throw new InterruptedIOException();
  HttpURLConnection c=(HttpURLConnection)safe(url).openConnection(); active=c;
  c.setConnectTimeout(9000);c.setReadTimeout(14000);c.setUseCaches(false);c.setInstanceFollowRedirects(false);
  agent(c);
  if(portal){
   String cookie="mac="+URLEncoder.encode(mac,"UTF-8")+"; stb_lang=en; timezone="+URLEncoder.encode(identity!=null?identity.getString("timezone"):TimeZone.getDefault().getID(),"UTF-8");
   if(identity!=null){
    cookie+="; adid="+identity.getString("adid");
    c.setRequestProperty("X-User-Agent",identity.getString("xagent"));
    c.setRequestProperty("Accept","*/*");
    if(address.endsWith("/server/load.php"))c.setRequestProperty("Referer",address.substring(0,address.length()-"server/load.php".length())+"c/");
   }
   c.setRequestProperty("Cookie",cookie);
   if(!bearer.isEmpty())c.setRequestProperty("Authorization","Bearer "+bearer);
  }
  try{
   if(cancelled)throw new InterruptedIOException();
   int code=c.getResponseCode();replyCode=code;
   if(code>=300&&code<400){
    if(redirects>=2)throw new Problem("The provider returned repeated redirects. Check the portal address.");
    URL src=c.getURL(),dst=sameSite(src,c.getHeaderField("Location"));
    String dest=dst.toString();
    if(portal){
     String base=endpoint(dst);
     if(base.equals(address)||(!dst.getPath().endsWith("/portal.php")&&!dst.getPath().endsWith("/server/load.php")))throw new Problem("The portal redirected to a web page. An authorized app endpoint is needed.");
     address=base;dest=base+"?"+src.getQuery();
    }
    c.disconnect();return read(dest,redirects+1);
   }
   if(code!=200)throw new Problem("Source returned HTTP "+code+". Check whether your provider supports this player.");
   try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] b=new byte[16384];int n;
    while((n=in.read(b))!=-1){
     if(cancelled)throw new InterruptedIOException();
     if(out.size()+n>32*1024*1024)throw new Problem("This list is too large. Ask for a smaller channel list.");
     out.write(b,0,n);
    }
    return out.toString("UTF-8").replaceFirst("^\uFEFF","");
   }
  }finally{c.disconnect();active=null;}
 }
 /** Last request attempted, for error messages. Fixed names only, never values. */
 volatile String step="start";
 String fetch(String type,String action,String extra)throws Exception{
  step=action;replyCode=-1;
  return read(address+"?type="+type+"&action="+action+extra+"&JsHttpRequest=1-xml");
 }
 /** get_profile fields in recorded order. Only session-dependent fields are filled in here. */
 String profileFields()throws Exception{
  if(identity==null)return "";
  StringBuilder q=new StringBuilder();JSONArray fields=identity.getJSONArray("profile");
  for(int i=0;i<fields.length();i++){
   JSONArray f=fields.getJSONArray(i);String k=f.getString(0),v=f.getString(1);
   if(k.equals("metrics"))v="{\"mac\":"+JSONObject.quote(mac)+",\"sn\":"+JSONObject.quote(identity.getString("sn"))+",\"model\":"+JSONObject.quote(identity.getString("model"))+",\"type\":\"STB\",\"uid\":\"\",\"random\":"+JSONObject.quote(random)+"}";
   else if(k.equals("timestamp"))v=String.valueOf(System.currentTimeMillis()/1000);
   else if(k.equals("not_valid_token"))v=String.valueOf(notValid);
   q.append('&').append(k).append('=').append(enc(v));
  }
  return q.toString();
 }
 /** Walks the channel array one object at a time so a very large list is never held as one JSON tree. */
 interface Row{void take(JSONObject o)throws Exception;}
 static void eachRow(String raw,Row row)throws Exception{
  Matcher m=Pattern.compile("\"data\"\\s*:\\s*\\[|\"js\"\\s*:\\s*\\[").matcher(raw);
  if(!m.find())throw new Problem("Portal access was not granted. No further sign-in was attempted.");
  int depth=0,start=-1;boolean q=false;
  for(int i=m.end();i<raw.length();i++){
   char ch=raw.charAt(i);
   if(q){if(ch=='\\')i++;else if(ch=='"')q=false;continue;}
   if(ch=='"')q=true;
   else if(ch=='{'){if(depth++==0)start=i;}
   else if(ch=='}'){if(--depth==0)row.take(new JSONObject(raw.substring(start,i+1)));}
   else if(ch==']'&&depth==0)return;
  }
  throw new Problem("The channel list was cut short. Try again later.");
 }
 Object request(String type,String action,String extra)throws Exception{
  String raw=fetch(type,action,extra);
  if(!raw.trim().startsWith("{"))throw new Problem("The portal returned a web page instead of channel data.");
  Object v=new JSONObject(raw).opt("js");
  if(!(v instanceof JSONObject||v instanceof JSONArray))throw new Problem("Portal access was not granted. No further sign-in was attempted.");
  return v;
 }
 static String clip(String s,int max){return s.substring(0,Math.min(max,s.length())).trim();}
 static boolean blocked(String text){return HIDE.matcher(text.replace('_',' ')).find();}
 void add(String title,String group,String logo,String path,String type,String note)throws Exception{
  String label=group+" "+title;
  if(title.trim().isEmpty()||title.contains("://")||group.contains("://")||path.isEmpty()||blocked(label)||paths.size()>=MAX)return;
  String lower=label.toLowerCase(Locale.ROOT);
  String lang=lower.contains("gujarati")?"Gujarati":lower.contains("hindi")?"Hindi":lower.contains("english")?"English":"";
  JSONObject item=new JSONObject();
  item.put("id","i"+paths.size()).put("title",clip(title,130)).put("genre",clip(group,80)).put("lang",lang).put("type",type)
    .put("sports",type.equals("Live TV")&&SPORTS.matcher(label).find()).put("note",note.contains("://")?"":clip(note,270));
  if((logo.startsWith("https://")||legacy&&logo.startsWith("http://"))&&logo.length()<1800&&!logo.contains("@"))item.put("poster",logo);
  paths.add(path);catalog.put(item);
 }
 void load()throws Exception{
  if(portal)loadPortal();else playlist(read(address));
  if(paths.size()==0)throw new Problem("No available listings were returned. Check your source and access.");
 }
 void playlist(String raw)throws Exception{
  String name="",group="",logo="",note="";
  if(!raw.trim().startsWith("#EXTM3U")&&!raw.trim().startsWith("#EXTINF:"))throw new Problem("This address did not return an M3U playlist.");
  if(raw.contains("#EXT-X-TARGETDURATION")||raw.contains("#EXT-X-STREAM-INF")){add("Live stream","","",address,"Live TV","");return;}
  try(BufferedReader r=new BufferedReader(new StringReader(raw))){
   for(String l;(l=r.readLine())!=null&&paths.size()<MAX;){
    l=l.trim();
    if(l.startsWith("#EXTINF:")){
     name="";logo="";group="";note="";
     int start=0;boolean q=false;
     for(int i=0;i<l.length();i++){if(l.charAt(i)=='"')q=!q;if(l.charAt(i)==','&&!q){start=i+1;break;}}
     if(start>0)name=l.substring(start).trim();
     Matcher m=ATTR.matcher(l);
     while(m.find()){
      String k=m.group(1).toLowerCase(Locale.ROOT),v=m.group(2);
      if(k.equals("group-title"))group=v;if(k.equals("tvg-logo"))logo=v;if(k.equals("tvg-name")&&name.isEmpty())name=v;
      if(k.equals("tvg-description"))note=v;
     }
    }else if(l.startsWith("#EXTGRP:"))group=l.substring(8);
    else if(!l.isEmpty()&&!l.startsWith("#")&&!name.isEmpty()){
     try{
      String link=safe(new URL(new URL(address),l).toString()).toString();
      String kind=(group+" "+link.split("\\?")[0]).toLowerCase(Locale.ROOT);
      String type=kind.matches(".*(series|shows|episodes|sitcom).*")?"Series":kind.matches(".*(movies?|cinema|vod|films?|video club|\\.mp4$|\\.mkv$).*")?"Movies":"Live TV";
      add(name,group,logo,link,type,note);
     }catch(IOException unsupported){}
     name="";
    }
   }
  }
 }
 void loadPortal()throws Exception{signIn();loadLists();}
 /** A second reader on the same session, so the list can be refreshed while this one serves the viewer. */
 Source twin()throws Exception{
  Source t=new Source(address,mac,true,true);t.address=address;t.identity=identity;t.bearer=bearer;t.random=random;t.notValid=notValid;return t;
 }
 /** Saves the lists for a fast start. Returns false, saving nothing, if a link holds account details. */
 boolean save(File f)throws Exception{
  String bare=mac.replace(":","").toLowerCase(Locale.ROOT);File tmp=new File(f.getPath()+".new");boolean clean=paths.size()>0&&vodCategories.length()>0;
  try(Writer w=new OutputStreamWriter(new java.util.zip.GZIPOutputStream(new FileOutputStream(tmp),65536),"UTF-8")){
   w.write("adom-lists-1\n"+vodCategories.toString().replace("\n"," ")+"\n");
   for(int i=0;clean&&i<paths.size();i++){
    String cmd=paths.get(i),low=cmd.toLowerCase(Locale.ROOT);JSONObject o=catalog.getJSONObject(i);
    if(low.replace("%3a","").replace(":","").contains(bare)||!bearer.isEmpty()&&cmd.contains(bearer)){clean=false;break;}
    w.write(flat(o.getString("title"))+"\t"+flat(o.getString("genre"))+"\t"+(o.optBoolean("guide")?"1":"0")+"\t"+flat(channelIds.containsKey(i)?channelIds.get(i):"")+"\t"+flat(cmd)+"\n");
   }
   w.write("end\n");
  }
  if(!clean||!tmp.renameTo(f)){tmp.delete();return false;}return true;
 }
 static String flat(String s){return s.replaceAll("[\\t\\r\\n]"," ");}
 /** Fills the lists from a saved file. False, with nothing kept, when it is missing or damaged. */
 boolean restore(File f){
  if(!f.exists())return false;boolean done=false;
  try(BufferedReader r=new BufferedReader(new InputStreamReader(new java.util.zip.GZIPInputStream(new FileInputStream(f),65536),"UTF-8"),65536)){
   if(!"adom-lists-1".equals(r.readLine()))return false;
   JSONArray c=new JSONArray(r.readLine());for(int i=0;i<c.length();i++){vodCategories.put(c.getJSONObject(i));vodAllowed.add(c.getJSONObject(i).getString("id"));}
   for(String l;(l=r.readLine())!=null;){
    if(l.equals("end")){done=paths.size()>0;break;}
    String[] p=l.split("\t",5);int at=paths.size();add(p[0],p[1],"",p[4],"Live TV","");
    if(paths.size()>at){channelIds.put(at,p[3]);if(p[2].equals("1"))catalog.getJSONObject(at).put("guide",true);}
   }
  }catch(Exception e){done=false;}
  if(!done){paths.clear();channelIds.clear();vodAllowed.clear();while(catalog.length()>0)catalog.remove(catalog.length()-1);while(vodCategories.length()>0)vodCategories.remove(vodCategories.length()-1);}
  return done;
 }
 /** GloTV sometimes answers a sign-in step with an empty list. The same request works moments later, so repeat it twice at most. */
 JSONObject answer(String type,String action,String extra)throws Exception{
  for(int i=0;;i++){
   long t=System.nanoTime();Object v=request(type,action,extra);timing+=action+(v instanceof JSONObject?" ":" (empty) ")+(System.nanoTime()-t)/1000000+" ms; ";
   if(v instanceof JSONObject)return (JSONObject)v;
   if(i==2)throw new Problem("GloTV is sending empty replies right now. Wait a minute, then choose Try again.");
   Thread.sleep(1500*(i+1));if(cancelled)throw new InterruptedIOException();
  }
 }
 /** The session is gone, usually because the phone signed in since. */
 static final class Ended extends Problem{Ended(boolean stuck){super(stuck?"Your GloTV session ended. Open Settings and choose Update channel list.":"GloTV signed this TV out. The phone may be using it. Choose this again to watch here.");}}
 interface Ask<T>{T get()throws Exception;}
 private boolean stuck=false;
 /** How many times this TV has signed itself back in. */
 volatile int returns=0;
 /** Signs in once more when the session has ended, then repeats the request once. Only for something a person just chose:
  *  background loading must never take the account away from the phone. After a refusal it stops until Update channel list. */
 <T> T again(boolean chosen,Ask<T> ask)throws Exception{
  if(stuck)throw new Ended(true);
  try{return ask.get();}catch(Ended e){
   if(!chosen||cancelled||!portal||identity==null)throw e;
   try{signIn();}catch(Problem p){stuck=true;throw p;}
   returns++;
   try{return ask.get();}catch(Ended twice){stuck=true;throw new Ended(true);}
  }
 }
 private JSONObject inSession(String type,String action,String extra)throws Exception{
  String raw=fetch(type,action,extra);JSONObject js=raw.trim().startsWith("{")?new JSONObject(raw).optJSONObject("js"):null;
  if(js==null)throw new Ended(false);return js;
 }
 /** Step names and durations only, for the device log. */
 volatile String timing="";
 void signIn()throws Exception{
  bearer="";timing="";
  step="address";resolveHome();
  JSONObject auth=answer("stb","handshake",identity==null?"":"&token=&prehash="+enc(identity.getString("prehash")));
  bearer=auth.getString("token");
  if(bearer.isEmpty()||bearer.indexOf('\n')>=0||bearer.indexOf('\r')>=0)throw new Problem("The provider did not open a session.");
  random=auth.optString("random");notValid=auth.optInt("not_valid",0)!=0?1:0;
  JSONObject profile=answer("stb","get_profile",profileFields());
  String status=profile.isNull("status")?null:profile.optString("status");
  boolean blockedFlag=profile.optBoolean("blocked")||profile.optInt("blocked",0)!=0;
  boolean blockFlag=profile.optBoolean("block")||profile.optInt("block",0)!=0;
  String issue=AccountCheck.assess(profile.length()==0,blockedFlag||blockFlag,status,profile.isNull("error")?null:profile.opt("error"));
  if(issue!=null){
   StringBuilder detail=new StringBuilder();
   for(String key:new String[]{"msg","block_msg","error","message"}){
    if(!profile.isNull(key)&&!Boolean.FALSE.equals(profile.opt(key)))detail.append(profile.optString(key)).append(" ");
   }
   for(String key:new String[]{"block_msg","msg","message","error"}){
    Object val=profile.opt(key);
    if(val instanceof String&&!((String)val).trim().isEmpty()){
     String text=ProviderNote.clean(((String)val).replace(mac,"[private]").replace(bearer,"[private]"));
     if(!text.isEmpty()){reason=text;break;}
    }
   }
   String explain=detail.toString().toLowerCase(Locale.ROOT).trim();
   report=PortalResult.summary(replyCode,status,blockedFlag,blockFlag,!explain.isEmpty());
   if(explain.matches("(?s).*(expired|expiration date has passed).*"))throw new Problem("The portal reports expired access for this player. Check with your provider.");
   if(explain.matches("(?s).*(not registered|not activated|not linked|device registration|device is unrecognized).*"))throw new Problem("The portal does not recognize this device registration. Your StbEmu settings have not changed.");
   if(explain.matches("(?s).*(unsupported device|unsupported model|unsupported player|not supported|unsupported firmware).*"))throw new Problem("The portal reports an unsupported player or device. Ask for a compatible playlist.");
   if(explain.matches("(?s).*(too many connections|connection limit|already connected|already logged in).*"))throw new Problem("The provider reports another active session. No stream was opened.");
   throw new Problem(issue);
  }
 }
 /** GloTV sometimes sends an empty list for a moment, so ask twice more before giving up. No extra sign-in. */
 void loadLists()throws Exception{
  for(int i=0;;i++){
   loadChannels();if(paths.size()>0||i==2)break;
   Thread.sleep(2000*(i+1));if(cancelled)throw new InterruptedIOException();
  }
  for(int i=0;vodCategories.length()==0&&i<3&&!cancelled;i++){if(i>0)Thread.sleep(1500*i);loadVodCategories();}
 }
 private void loadChannels()throws Exception{
  JSONArray groups=(JSONArray)request("itv","get_genres","");
  Map<String,String> tags=new HashMap<>();Set<String> hide=new HashSet<>();
  for(int i=0;i<groups.length();i++){
   JSONObject g=groups.getJSONObject(i);String key=g.optString("id");
   tags.put(key,g.optString("title"));if(g.optInt("censored")==1||g.optBoolean("censored"))hide.add(key);
  }
  eachRow(fetch("itv","get_all_channels","&force_ch_link_check="),c->{
   String key=c.optString("tv_genre_id");
   if(hide.contains(key)||c.optInt("censored")==1||c.optBoolean("censored")||c.optInt("locked")==1||c.optInt("enable",1)==0||!tags.containsKey(key))return;
   int before=catalog.length();
   String logo=c.optString("logo");
   if(logo.startsWith("/")&&!logo.startsWith("//"))logo=new URL(new URL(address),logo).toString();
   add(c.optString("name"),tags.get(key),logo,c.optString("cmd"),"Live TV","");
   if(catalog.length()>before){channelIds.put(before,c.optString("id"));if(!text(c,"xmltv_id",80).isEmpty())catalog.getJSONObject(before).put("guide",true);}
  });
 }
 final Map<Integer,String> channelIds=new java.util.concurrent.ConcurrentHashMap<>();
 /** Current and upcoming programmes for one channel. */
 JSONArray guide(int index)throws Exception{
  JSONArray out=new JSONArray();String id=channelIds.get(index);if(id==null||id.isEmpty())return out;
  String raw=fetch("itv","get_short_epg","&ch_id="+enc(id)+"&size=10");
  if(!raw.trim().startsWith("{"))return out;
  JSONArray rows=new JSONObject(raw).optJSONArray("js");
  for(int i=0;rows!=null&&i<rows.length();i++){
   JSONObject r=rows.getJSONObject(i);String name=text(r,"name",120),about=text(r,"descr",320);long s=r.optLong("start_timestamp"),e=r.optLong("stop_timestamp");
   if(name.isEmpty()||name.equalsIgnoreCase("No details available")||e<=s)continue;
   out.put(new JSONObject().put("t",name).put("d",about.equalsIgnoreCase("No details available")?"":about).put("s",s).put("e",e));
  }
  return out;
 }
 /** Movie and series categories the portal does not mark as adult. */
 final JSONArray vodCategories=new JSONArray();
 final Set<String> vodAllowed=new HashSet<>();
 void loadVodCategories(){
  try{
   JSONArray raw=(JSONArray)request("vod","get_categories","");
   for(int i=0;i<raw.length();i++){
    JSONObject c=raw.getJSONObject(i);String id=c.optString("id"),title=c.optString("title").trim();
    if(id.equals("*")||c.optInt("censored")==1||c.optBoolean("censored")||HIDE.matcher(title).find())continue;
    vodCategories.put(new JSONObject().put("id",id).put("title",clip(title,80)));vodAllowed.add(id);
   }
  }catch(Exception e){/* live TV still works without the library */}
 }
 static String text(JSONObject o,String k,int max){return o.isNull(k)?"":clip(o.optString(k),max);}
 static boolean flag(JSONObject o,String k){return o.optBoolean(k)||o.optInt(k,0)!=0;}
 /** One page of the library, a title's seasons, a season's episodes, or an episode's files. */
 JSONObject library(JSONObject ask)throws Exception{
  String cat=ask.optString("cat","*"),search=ask.optString("search","");
  if(!cat.equals("*")&&!vodAllowed.contains(cat))throw new Problem("That category isn’t available.");
  String extra="&movie_id="+enc(ask.optString("movie","0"))+"&season_id="+enc(ask.optString("season","0"))+"&episode_id="+enc(ask.optString("episode","0"))
   +"&category="+enc(cat)+"&fav=0&sortby=added&hd=0&not_ended=0&p="+Math.max(1,ask.optInt("page",1))+(search.isEmpty()?"":"&search="+enc(search));
  JSONObject js=inSession("vod","get_ordered_list",extra);
  JSONArray rows=js.optJSONArray("data"),out=new JSONArray();
  for(int i=0;rows!=null&&i<rows.length();i++){
   JSONObject r=rows.getJSONObject(i),o=new JSONObject();
   if(flag(r,"censored")||flag(r,"lock"))continue;
   String home=r.optString("category_id");
   if(cat.equals("*")&&!home.isEmpty()&&!vodAllowed.contains(home))continue;
   String kind=flag(r,"is_file")?"file":flag(r,"is_episode")?"episode":flag(r,"is_season")?"season":"title";
   o.put("kind",kind).put("id",text(r,"id",24)).put("t",text(r,"name",160)).put("cmd",text(r,"cmd",400));
   if(kind.equals("season"))o.put("n",r.optInt("season_number"));
   if(kind.equals("episode"))o.put("n",r.optInt("series_number")).put("name",text(r,"series_name",160));
   if(kind.equals("title")){
    String pic=text(r,"screenshot_uri",800);if(pic.isEmpty())pic=text(r,"pic",800);
    if(pic.startsWith("/")&&!pic.startsWith("//"))pic=new URL(new URL(address),pic).toString();
    if(!(pic.startsWith("http://")||pic.startsWith("https://"))||pic.contains("@"))pic="";
    o.put("p",pic).put("series",flag(r,"is_series")).put("y",text(r,"year",10)).put("g",text(r,"genres_str",90)).put("d",text(r,"description",600))
     .put("dir",text(r,"director",90)).put("act",text(r,"actors",160)).put("r",text(r,"rating_imdb",5)).put("min",text(r,"time",8)).put("cat",cat.equals("*")?home:cat);
    JSONObject m=ratings==null?null:ratings.find(o.getString("t"),o.getString("y"),o.getBoolean("series"));if(m!=null)o.put("im",m);
   }
   out.put(o);
  }
  return new JSONObject().put("total",js.optInt("total_items")).put("per",Math.max(1,js.optInt("max_page_items",14))).put("items",out);
 }
 Ratings ratings;
 String libraryStream(String cmd,String series)throws Exception{
  if(!cmd.startsWith("/media/"))throw new Problem("This title has no playable file.");
  JSONObject reply=inSession("vod","create_link","&cmd="+enc(cmd)+"&series="+enc(series)+"&forced_storage=&disable_ad=0&download=0&force_ch_link_check=0");
  return playable(reply);
 }
 String playable(JSONObject reply)throws Exception{
  String link=reply.isNull("cmd")?"":reply.optString("cmd").trim().replaceFirst("^(ffmpeg|ffrt|auto)\\s+","");
  if(link.isEmpty())throw new Problem("GloTV didn’t provide a stream for this right now.");
  return safe(link).toString();
 }
 String stream(int index)throws Exception{
  String link=paths.get(index);
  if(portal){
   JSONObject reply=inSession("itv","create_link","&cmd="+enc(link)+"&series=&forced_storage=0&disable_ad=0&download=0&force_ch_link_check=0");
   return playable(reply);
  }
  return safe(link).toString();
 }
}
