import com.android.apksig.ApkVerifier;
import java.io.File;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Verify the APK signature and pin its sole signer by DER bytes, never by CLI output wording. */
class VerifyDebugSigner {
    static final String EXPECTED = "fed9626f03e0e6ea239d526badd0bacfd7bc3bd4010a9ab164663ae874570fe3";
    public static void main(String[] args) throws Exception {
        var result = new ApkVerifier.Builder(new File(args[0])).build().verify();
        if (!result.isVerified() || result.getSignerCertificates().size() != 1) {
            throw new IllegalStateException("::error::Invalid APK signature: " + result.getErrors());
        }
        var certificate = result.getSignerCertificates().get(0);
        var digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded()));
        if (!EXPECTED.equals(digest)) throw new IllegalStateException("::error::Unexpected APK signer SHA-256: " + digest);
        System.out.println("Verified debug APK signer: " + digest);
    }
}
