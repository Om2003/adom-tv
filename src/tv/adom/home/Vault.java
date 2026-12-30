package tv.adom.home;
import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.security.KeyStore;
import org.json.JSONObject;
class Vault {
 static final String NAME="adom.source.v1";
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("source",0);}
 static SecretKey key(boolean create)throws Exception{
  KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
  if(!store.containsAlias(NAME)&&create){
   KeyGenerator key=KeyGenerator.getInstance("AES","AndroidKeyStore");
   key.init(new KeyGenParameterSpec.Builder(NAME,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
   return key.generateKey();
  }return (SecretKey)store.getKey(NAME,null);
 }
 static void put(Context c,String raw)throws Exception{
  Cipher box=Cipher.getInstance("AES/GCM/NoPadding");box.init(Cipher.ENCRYPT_MODE,key(true));
  byte[] encrypted=box.doFinal(raw.getBytes("UTF-8"));
  if(!prefs(c).edit().putString("nonce",Base64.encodeToString(box.getIV(),2)).putString("enc",Base64.encodeToString(encrypted,2)).commit())throw new java.io.IOException();
 }
 static Source decode(String raw)throws Exception{
  JSONObject o=new JSONObject(raw);Source s=new Source(o.getString("url"),o.getString("mac"),true,true);s.identity=o.optJSONObject("identity");return s;
 }
 static Source read(Context c)throws Exception{return decode(raw(c));}
 static String extra(Context c,String k){try{return new JSONObject(raw(c)).optString(k);}catch(Exception e){return "";}}
 static String raw(Context c)throws Exception{
  SharedPreferences p=prefs(c);
  Cipher box=Cipher.getInstance("AES/GCM/NoPadding");box.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(p.getString("nonce",""),2)));
  return new String(box.doFinal(Base64.decode(p.getString("enc",""),2)),"UTF-8");
 }
}
