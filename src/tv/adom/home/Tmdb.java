package tv.adom.home;
import java.io.*;
import java.net.*;
import org.json.*;
/** Fallback scores for titles IMDb's table doesn't have. Sends only a title and year, over HTTPS. */
final class Tmdb {
 static final int MIN_VOTES=10;
 static String genre(int id){switch(id){case 28:return "Action";case 12:return "Adventure";case 16:return "Animation";case 35:return "Comedy";case 80:return "Crime";case 99:return "Documentary";case 18:return "Drama";case 10751:case 10762:return "Family";case 14:return "Fantasy";case 36:return "History";case 27:return "Horror";case 10402:return "Music";case 9648:return "Mystery";case 10749:return "Romance";case 878:return "Sci-Fi";case 53:return "Thriller";case 10752:return "War";case 37:return "Western";case 10764:return "Reality";case 10766:return "Drama";case 10759:return "Action";case 10763:return "News";case 10767:return "Talk show";default:return "";}}
 /** Accept only the same name (either language) and a close year, so a wrong film's score is never shown. */
 static JSONObject pick(JSONObject reply,String title,int year)throws Exception{
  JSONArray a=reply.optJSONArray("results");String want=Ratings.norm(Ratings.tidy(title));JSONObject best=null;
  for(int i=0;a!=null&&i<a.length();i++){
   JSONObject r=a.getJSONObject(i);boolean named=false;
   for(String k:new String[]{"title","name","original_title","original_name"})if(!r.isNull(k)&&Ratings.norm(r.optString(k)).equals(want))named=true;
   int y=Ratings.year(r.optString("release_date",r.optString("first_air_date","")));
   if(i==0&&a.length()==1&&y==year)named=true; // sole hit for an alternate title in the exact year
   if(named&&Math.abs(y-year)<=1&&(best==null||r.optInt("vote_count")>best.optInt("vote_count")))best=r;
  }
  if(best==null)return null;
  JSONArray g=new JSONArray(),ids=best.optJSONArray("genre_ids");for(int i=0;ids!=null&&i<ids.length();i++){String n=genre(ids.getInt(i));if(!n.isEmpty())g.put(n);}
  boolean enough=best.optInt("vote_count")>=MIN_VOTES;
  return new JSONObject().put("r",enough?Math.round(best.optDouble("vote_average",0)*10)/10.0:0).put("v",best.optInt("vote_count")).put("g",g).put("src","TMDB").put("o",best.optString("original_language",""));
 }
 static JSONObject fetch(String key,String title,String when,boolean series)throws Exception{
  int y=Ratings.year(when);if(y==0)return null;
  URL u=new URL("https://api.themoviedb.org/3/search/"+(series?"tv":"movie")+"?api_key="+URLEncoder.encode(key,"UTF-8")+"&query="+URLEncoder.encode(Ratings.tidy(title),"UTF-8")+(series?"&first_air_date_year=":"&year=")+y);
  HttpURLConnection c=(HttpURLConnection)u.openConnection();c.setConnectTimeout(6000);c.setReadTimeout(8000);
  try{
   if(c.getResponseCode()!=200)throw new IOException();
   ByteArrayOutputStream o=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1&&o.size()<1000000)o.write(b,0,n);}
   return pick(new JSONObject(o.toString("UTF-8")),title,y);
  }finally{c.disconnect();}
 }
}
