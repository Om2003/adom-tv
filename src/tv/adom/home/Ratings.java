package tv.adom.home;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.*;
import org.json.*;
/** Offline IMDb scores (see tools/build_ratings.py). The table is memory-mapped, never loaded whole. */
final class Ratings {
 static final int ROW=20;
 static final String[] GENRES={"Action","Adventure","Animation","Biography","Comedy","Crime","Documentary","Drama","Family","Fantasy","Game show","History","Horror","Music","Musical","Mystery","News","Reality","Romance","Sci-Fi","Sport","Talk show","Thriller","War","Western"};
 final ByteBuffer data;final int rows;
 Ratings(ByteBuffer b){data=b;rows=b.capacity()/ROW;}
 /** GloTV adds quality and language tags to names. Remove them before matching. */
 static String tidy(String t){
  return t.replaceAll("[\\[(][^\\])]*[\\])]"," ").replaceAll("(?i)[\\s\\-:|]+(?:4k|uhd|fhd|hd|3d|hdcam|cam|hdts|hdrip|web-?dl|(?:hindi|tamil|telugu|english|punjabi)\\s+dub(?:bed)?|dubbed|with english subtitles?|esubs?)(?=\\s|$)"," ").replaceAll("\\s+"," ").trim();
 }
 static String norm(String t){
  t=Normalizer.normalize(t,Normalizer.Form.NFKD).toLowerCase(Locale.ROOT).replace("&"," and ").replaceAll("\\p{Mn}+","").replaceAll("['’`.]","").replaceAll("[^\\p{L}\\p{N}]+"," ").trim();
  return t.replaceFirst("^(the|a|an) ","");
 }
 static long hash(String t,boolean series)throws Exception{return ByteBuffer.wrap(MessageDigest.getInstance("SHA-1").digest(((series?"1":"0")+norm(t)).getBytes("UTF-8"))).getLong();}
 static int year(String y){java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?:19|20)\\d\\d").matcher(y);return m.find()?Integer.parseInt(m.group()):0;}
 /** null when there is no confident match: the year must agree within one. */
 JSONObject find(String title,String when,boolean series)throws Exception{
  int y=year(when);if(y==0)return null;String t=tidy(title);if(norm(t).isEmpty())return null;
  long key=hash(t,series);int lo=0,hi=rows;
  while(lo<hi){int mid=(lo+hi)>>>1;if((data.getLong(mid*ROW)^Long.MIN_VALUE)<(key^Long.MIN_VALUE))lo=mid+1;else hi=mid;}
  int best=-1,votes=0;
  for(;lo<rows&&data.getLong(lo*ROW)==key;lo++){int v=data.getInt(lo*ROW+12);if(Math.abs((data.getShort(lo*ROW+16)&0xffff)-y)<=1&&v>votes){best=lo;votes=v;}}
  if(best<0)return null;
  int bits=data.getInt(best*ROW+8);JSONArray g=new JSONArray();for(int i=0;i<GENRES.length;i++)if((bits>>>i&1)==1)g.put(GENRES[i]);
  return new JSONObject().put("r",(data.get(best*ROW+18)&0xff)/10.0).put("v",votes).put("g",g).put("src","IMDb");
 }
}
