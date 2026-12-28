package com.yoet.apkforge.mobile;

import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;
import java.io.*;
import java.util.*;
import java.security.*;
import java.security.cert.X509Certificate;

/** User-selected PKCS12 is opened only after Gradle exits. No passwords in tasks or files. */
final class ReleaseKey {
  static String sign(InputStream stream, char[] password, String alias, File input, File output)throws Exception {
    try {
      KeyStore keys=KeyStore.getInstance("PKCS12");
      keys.load(stream,password);
      if(alias.isEmpty()){
        for(String name:Collections.list(keys.aliases()))if(keys.isKeyEntry(name)){
          if(!alias.isEmpty())throw new IOException("Multiple keys: select alias");
          alias=name;
        }
      }
      Key key=keys.getKey(alias,password);
      if(!(key instanceof PrivateKey))throw new IOException("Private key not found");
      List<X509Certificate> chain=new ArrayList<>();
      for(java.security.cert.Certificate c:keys.getCertificateChain(alias))chain.add((X509Certificate)c);
      chain.get(0).checkValidity();
      ApkSigner.SignerConfig config=new ApkSigner.SignerConfig.Builder("USER",(PrivateKey)key,chain).build();
      new ApkSigner.Builder(Collections.singletonList(config)).setInputApk(input).setOutputApk(output)
          .setV4SigningEnabled(false).build().sign();
      ApkVerifier.Result v=new ApkVerifier.Builder(output).build().verify();
      if(!v.isVerified()||v.getSignerCertificates().size()!=1||!chain.get(0).equals(v.getSignerCertificates().get(0)))
        throw new IOException("Signer mismatch");
      return Fileset.hex(MessageDigest.getInstance("SHA-256").digest(chain.get(0).getEncoded()));
    }finally{Arrays.fill(password,'\0');}
  }
}
