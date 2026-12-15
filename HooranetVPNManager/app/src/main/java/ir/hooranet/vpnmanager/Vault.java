package ir.hooranet.vpnmanager;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONObject;

final class Vault {
    private static final String ALIAS="hooranet_credentials_v1";
    private static final int ROUNDS=600000;
    private static SecretKey deviceKey() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if(ks.containsAlias(ALIAS)) return (SecretKey)ks.getKey(ALIAS,null);
        KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
        return kg.generateKey();
    }
    private static String b64(byte[] b){return Base64.encodeToString(b,Base64.NO_WRAP);}
    private static byte[] bytes(String s){return Base64.decode(s,Base64.NO_WRAP);}
    static String seal(String s) throws Exception {
        if(s==null||s.isEmpty())return "";
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,deviceKey());
        return b64(c.getIV())+":"+b64(c.doFinal(s.getBytes(StandardCharsets.UTF_8)));
    }
    static String open(String s) throws Exception {
        if(s==null||s.isEmpty())return "";
        String[] p=s.split(":",2);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE,deviceKey(),new GCMParameterSpec(128,bytes(p[0])));
        return new String(c.doFinal(bytes(p[1])),StandardCharsets.UTF_8);
    }
    private static SecretKey backupKey(String pass,byte[] salt) throws Exception {
        PBEKeySpec spec=new PBEKeySpec(pass.toCharArray(),salt,ROUNDS,256);
        try{return new SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(),"AES");}
        finally{spec.clearPassword();}
    }
    static String encryptBackup(String json,String pass) throws Exception {
        byte[] salt=new byte[16],iv=new byte[12]; SecureRandom r=new SecureRandom(); r.nextBytes(salt); r.nextBytes(iv);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,backupKey(pass,salt),new GCMParameterSpec(128,iv));
        return new JSONObject().put("format","hooranet-encrypted-v1").put("salt",b64(salt)).put("iv",b64(iv))
            .put("data",b64(c.doFinal(json.getBytes(StandardCharsets.UTF_8)))).toString();
    }
    static boolean encrypted(String json) throws Exception {return "hooranet-encrypted-v1".equals(new JSONObject(json).optString("format"));}
    static String decryptBackup(String json,String pass) throws Exception {
        JSONObject o=new JSONObject(json);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE,backupKey(pass,bytes(o.getString("salt"))),new GCMParameterSpec(128,bytes(o.getString("iv"))));
        return new String(c.doFinal(bytes(o.getString("data"))),StandardCharsets.UTF_8);
    }
}
