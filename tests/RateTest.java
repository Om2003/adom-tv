package tv.adom.home;
import org.json.*;import java.io.*;import java.nio.channels.FileChannel;import java.nio.file.*;
public class RateTest{
 static int ok=0;static void t(boolean b,String n){if(!b)throw new AssertionError(n);ok++;}
 public static void main(String[] a)throws Exception{
  RandomAccessFile f=new RandomAccessFile(a[0],"r");Ratings r=new Ratings(f.getChannel().map(FileChannel.MapMode.READ_ONLY,0,f.length()));
  t(r.find("Bad Monkey","2024",true).getDouble("r")==7.4,"tv");t(r.find("Chor Nikal Ke Bhaga (Hindi) 4K","2023",false).getDouble("r")==7.2,"tags");t(r.find("3 Idiots","2009",false).getDouble("r")==8.4,"digits");
  t(r.find("Bad Monkey","2010",true)==null,"wrong year");t(r.find("Bad Monkey","",true)==null,"no year");t(r.find("Zzqx Nothing Here","2020",false)==null,"unknown");t(r.find("Kill","2023",false).getJSONArray("g").toString().contains("Action"),"genres");
  JSONObject rep=new JSONObject("{results:[{title:'Last Film Show',original_title:'Chhello Show',release_date:'2021-06-10',vote_average:7.3,vote_count:90,genre_ids:[18]},{title:'Other',original_title:'Other',release_date:'2021-01-01',vote_average:9,vote_count:9000,genre_ids:[]}]}");
  t(Tmdb.pick(rep,"Chhello Show",2021).getDouble("r")==7.3,"alt title");t(Tmdb.pick(rep,"Different Film",2021)==null,"no guess");t(Tmdb.pick(new JSONObject("{results:[{title:'Haiwaan',release_date:'2026-09-11',vote_average:4,vote_count:1}]}"),"Haiwaan",2026).getDouble("r")==0,"few votes hidden");
  long s=System.nanoTime();for(int i=0;i<2000;i++)r.find("Bad Monkey "+i,"2024",true);System.out.println(ok+" rating checks passed; per lookup us="+(System.nanoTime()-s)/2000000);
 }}
