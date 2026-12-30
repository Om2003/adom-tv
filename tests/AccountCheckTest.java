package tv.adom.home;
class AccountCheckTest {
 public static void main(String[] a){
  assert AccountCheck.assess(true,false,null,null)!=null;
  assert AccountCheck.assess(false,true,"0",null)!=null;
  assert AccountCheck.assess(false,false,"1",null)!=null;
  assert AccountCheck.assess(false,false,"inactive","")!=null;
  assert AccountCheck.assess(false,false,"0","denied")!=null;
  assert AccountCheck.assess(false,false,"0",true)!=null;
  assert AccountCheck.assess(false,false,"0",null)==null;
  assert AccountCheck.assess(false,false,"0",false)==null;
  assert AccountCheck.assess(false,false,"0","")==null;
  assert AccountCheck.assess(false,false,"1",null).contains("blocked");
  assert AccountCheck.assess(false,false,"2",null).contains("login");
  assert AccountCheck.assess(false,false,"3",null).contains("unsupported");
  assert AccountCheck.assess(false,true,"2",null).contains("blocked");
  System.out.println("13 local profile checks passed");
 }
}
