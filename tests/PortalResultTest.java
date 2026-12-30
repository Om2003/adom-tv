package tv.adom.home;
class PortalResultTest {
 public static void main(String[] a) {
  assert PortalResult.statusLabel(null).equals("absent");
  assert PortalResult.statusLabel(" 1 ").equals("1");
  assert PortalResult.statusLabel("234567").equals("other");
  assert PortalResult.statusLabel("do not display").equals("other");
  assert PortalResult.summary(200,"1",false,false,true).contains("status 1 · blocked clear · block clear · message present");
  assert PortalResult.summary(200,null,true,false,false).contains("status absent · blocked set · block clear · message absent");
  assert PortalResult.summary(200,"0",false,true,true).contains("status 0 · blocked clear · block set");
  System.out.println("7 status and redaction checks passed");
 }
}
