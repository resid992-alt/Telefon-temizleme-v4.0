import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;
import java.io.File;
import java.io.FileInputStream;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.List;

public final class LocalApk {
    public static void main(String[] args) throws Exception {
        File apk = new File(args[0]);
        if (args.length == 3) {
            KeyStore ks = KeyStore.getInstance("PKCS12");
            char[] password = System.getenv("GUARDIAN_SIGN").toCharArray();
            try (FileInputStream in = new FileInputStream(args[1])) { ks.load(in, password); }
            PrivateKey key = (PrivateKey) ks.getKey("guardian", password);
            X509Certificate cert = (X509Certificate) ks.getCertificate("guardian");
            var identity = new ApkSigner.SignerConfig.Builder("guardian", key, List.of(cert)).build();
            File signed = new File(args[2]);
            if (signed.exists()) throw new IllegalStateException("Refusing to replace existing APK");
            new ApkSigner.Builder(List.of(identity)).setInputApk(apk).setOutputApk(signed)
                .setMinSdkVersion(30).setV1SigningEnabled(false).setV2SigningEnabled(true)
                .setV3SigningEnabled(true).setV4SigningEnabled(false).build().sign();
            apk = signed;
        }
        var result = new ApkVerifier.Builder(apk).setMinCheckedPlatformVersion(30).build().verify();
        if (!result.isVerified()) throw new IllegalStateException(result.getErrors().toString());
        System.out.printf("Verified %s, v2=%s, v3=%s%n",apk.getName(),result.isVerifiedUsingV2Scheme(),result.isVerifiedUsingV3Scheme());
        for (X509Certificate cert: result.getSignerCertificates()) {
            var sha = MessageDigest.getInstance("SHA-256").digest(cert.getEncoded());
            System.out.println("Certificate SHA-256 " + HexFormat.of().formatHex(sha));
        }
    }
}
