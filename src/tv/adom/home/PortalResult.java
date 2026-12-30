package tv.adom.home;

/** Safe status text only. Never render free-form portal replies or any identifier. */
final class PortalResult {
 static String statusLabel(String s){
  if(s==null)return "absent";
  String n=s.trim();
  return n.matches("[0-9]{1,3}")?n:"other";
 }
 static String summary(int http, String status,boolean blocked,boolean block,boolean detail){
  return "Profile reply · HTTP "+http+" · status "+statusLabel(status)+" · blocked "+(blocked?"set":"clear")+" · block "+(block?"set":"clear")+" · message "+(detail?"present":"absent");
 }
}
