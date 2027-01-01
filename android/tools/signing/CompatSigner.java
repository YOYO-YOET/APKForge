import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;
import javax.swing.*;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;

/** Sign only the exact release binary inspected at packaging time, with the 0.9.2 Compat identity. */
public final class CompatSigner {
    static final String ORIGINAL = "acd38a6cd1d627d3bffb2491ad66f4a57ece58096dc20ef0408239125879340e";
    static String hex(byte[] bytes) {
        StringBuilder result=new StringBuilder();
        for(byte b:bytes) result.append(String.format("%02x", b & 255));
        return result.toString();
    }
    static String certificate(X509Certificate cert) throws Exception {
        return hex(MessageDigest.getInstance("SHA-256").digest(cert.getEncoded()));
    }
    static void sign(Path apk, Path store, char[] password, char[] entry, Path output) throws Exception {
        if(Files.exists(output)) throw new IOException("输出文件已存在 / Output exists");
        Path temp = Files.createTempDirectory(output.toAbsolutePath().getParent(), "forge-sign-");
        Path source=temp.resolve("verified.apk");
        Path signed=temp.resolve("signed.apk");
        try {
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            try(InputStream input=new DigestInputStream(Files.newInputStream(apk),digest)) {
                Files.copy(input, source);
            }
            try(InputStream hash=CompatSigner.class.getResourceAsStream("/unsigned.sha256")) {
                if(hash==null || !hex(digest.digest()).equals(new String(hash.readAllBytes(), "US-ASCII").trim()))
                    throw new IOException("请选择配套的未签名 APK / Wrong unsigned APK");
            }
            KeyStore keys=KeyStore.getInstance(store.toFile(),password);
            String alias=null;
            for(String name:Collections.list(keys.aliases())) {
                if(keys.isKeyEntry(name) && keys.getCertificate(name) instanceof X509Certificate &&
                   ORIGINAL.equals(certificate((X509Certificate)keys.getCertificate(name)))) {
                    alias=name;
                    break;
                }
            }
            if(alias==null) throw new IOException("密钥与 0.9.2 共存版证书不符 / Wrong certificate");
            PrivateKey key=(PrivateKey)keys.getKey(alias,entry.length==0 ? password : entry);
            List<X509Certificate> chain=new ArrayList<>();
            for(java.security.cert.Certificate c:keys.getCertificateChain(alias)) chain.add((X509Certificate)c);
            chain.get(0).checkValidity();
            ApkSigner.SignerConfig cfg=new ApkSigner.SignerConfig.Builder("YOET",key,chain).build();
            new ApkSigner.Builder(Collections.singletonList(cfg)).setInputApk(source.toFile())
              .setOutputApk(signed.toFile()).setV3SigningEnabled(true).setV4SigningEnabled(false).build().sign();
            ApkVerifier.Result result=new ApkVerifier.Builder(signed.toFile()).build().verify();
            if(!result.isVerified() || !result.isVerifiedUsingV3Scheme() ||
               result.getSignerCertificates().size()!=1 || !ORIGINAL.equals(certificate(result.getSignerCertificates().get(0))))
                throw new IOException("签名校验失败 / Signature verification failed");
            Files.move(signed, output);
        } finally {
            Arrays.fill(password,'\0');
            Arrays.fill(entry,'\0');
            Files.deleteIfExists(signed);
            Files.deleteIfExists(source);
            Files.deleteIfExists(temp);
        }
    }
    public static void main(String[] args) throws Exception {
        if(args.length==3) {
            Console console=System.console();
            if(console==null) throw new IOException("Run in an interactive terminal");
            sign(Path.of(args[0]),Path.of(args[1]),console.readPassword("Store password: "),
                 console.readPassword("Key password (blank = same): "), Path.of(args[2]));
            System.out.println("Verified v3: "+ORIGINAL);
            return;
        }
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        JFileChooser chooser=new JFileChooser();
        chooser.setDialogTitle("选择 0.9.3 未签名 APK / Select unsigned APK");
        if(chooser.showOpenDialog(null)!=JFileChooser.APPROVE_OPTION)return;
        Path apk=chooser.getSelectedFile().toPath();
        chooser.setSelectedFile(null);
        chooser.setDialogTitle("选择 0.9.2 共存版签名密钥 / Original JKS or PKCS12");
        if(chooser.showOpenDialog(null)!=JFileChooser.APPROVE_OPTION)return;
        Path store=chooser.getSelectedFile().toPath();
        Path output=apk.resolveSibling("APKForge-0.9.3-Compat-arm64.apk");
        JPasswordField pass=new JPasswordField(), entry=new JPasswordField();
        Object[] fields={"密钥库密码 / Store password",pass,"私钥密码（相同时留空）/ Key password",entry};
        if(JOptionPane.showConfirmDialog(null,fields,"APK Forge · Offline",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        try {
            sign(apk,store,pass.getPassword(),entry.getPassword(),output);
            JOptionPane.showMessageDialog(null,"已通过 v3 验签 / Verified\n"+output+"\n"+ORIGINAL);
        } catch(Exception ex) {
            JOptionPane.showMessageDialog(null,ex.toString(),"签名失败 / Signing failed",JOptionPane.ERROR_MESSAGE);
        } finally {
            pass.setText("");
            entry.setText("");
        }
    }
}
