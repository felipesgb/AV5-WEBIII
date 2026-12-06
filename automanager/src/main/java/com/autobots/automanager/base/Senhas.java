package com.autobots.automanager.base;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
public final class Senhas {
 private Senhas() {}
 public static String hash(String senha) {
  if(senha.isBlank()) return senha;
  try {
   byte[] salt=new byte[16]; new SecureRandom().nextBytes(salt);
   var spec=new PBEKeySpec(senha.toCharArray(),salt,210000,256);
   byte[] hash=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); spec.clearPassword();
   return "pbkdf2-sha256$210000$"+Base64.getEncoder().encodeToString(salt)+"$"+Base64.getEncoder().encodeToString(hash);
  } catch(java.security.GeneralSecurityException ex) { throw new IllegalStateException(ex); }
 }
 public static boolean verificar(String senha, String codificada) {
  if (senha == null || codificada == null || senha.length() > 1024) return false;
  try {
   String[] partes = codificada.split("\\$");
   if (partes.length != 4 || !partes[0].equals("pbkdf2-sha256") || !partes[1].equals("210000")) return false;
   byte[] sal = Base64.getDecoder().decode(partes[2]);
   byte[] esperado = Base64.getDecoder().decode(partes[3]);
   if (sal.length != 16 || esperado.length != 32) return false;
   var spec = new PBEKeySpec(senha.toCharArray(), sal, 210000, 256);
   try {
    byte[] calculado = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
    return java.security.MessageDigest.isEqual(esperado, calculado);
   } finally { spec.clearPassword(); }
  } catch (java.security.GeneralSecurityException | IllegalArgumentException ex) { return false; }
 }
}
