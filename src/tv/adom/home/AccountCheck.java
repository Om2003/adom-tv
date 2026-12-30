package tv.adom.home;
final class AccountCheck {
 static String assess(boolean empty,boolean blocked,String status,Object error){
  if(empty)return "The portal returned an empty profile. No channel request was sent.";
  if(status!=null)status=status.trim();
  if(blocked||"1".equals(status))return "The portal blocked this profile in ADOM TV. Ask your provider about another player.";
  if("2".equals(status))return "The portal requires a provider login and password. Ask for a secure sign-in or playlist.";
  if(status!=null&&!"0".equals(status))return "This portal returned an unsupported profile status. No stream was opened.";
  if(error!=null&&!Boolean.FALSE.equals(error)&&!error.toString().trim().isEmpty())
    return "The portal reported a profile error. Ask the provider to confirm this player is supported.";
  return null;
 }
}
