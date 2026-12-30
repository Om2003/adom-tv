package tv.adom.home;
final class ProviderNote {
 static String clean(String raw){
  String msg=raw.replaceAll("<[^>]*>"," ").replaceAll("[\\p{Cc}\\p{Cf}]"," ").replaceAll("(?i)(?:https?://|www[.])\\S+|\\S+@\\S+|(?:[A-Fa-f0-9]{2}[:-]){5}[A-Fa-f0-9]{2}|\\b[a-zA-Z0-9_.-]{20,}\\b|[0-9]{4,}","[private]").replaceAll("(?i)\\b(login|password|token|username|serial|user|pin|mac|device id)\\s*[:=]\\s*\\S+","$1 [private]").replaceAll("\\s+"," ").trim();
  return msg.length()>180?msg.substring(0,177)+"…":msg;
 }
}
