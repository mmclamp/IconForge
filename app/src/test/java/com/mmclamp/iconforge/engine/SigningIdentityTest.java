package com.mmclamp.iconforge.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.security.KeyPair;
import java.security.cert.X509Certificate;
import java.util.regex.Pattern;

public class SigningIdentityTest {

    @Test
    public void generatesRsa2048AndSelfSignedCertificate() throws Exception {
        KeyPair kp = SigningIdentity.generateKeyPair();
        assertEquals("RSA", kp.getPublic().getAlgorithm());

        X509Certificate cert = SigningIdentity.createSelfSignedCertificate(kp, "IconForge Test");
        // Self-signed: verifies with its own public key, currently valid.
        cert.verify(kp.getPublic());
        cert.checkValidity();
        assertTrue(cert.getSubjectX500Principal().getName().contains("CN=IconForge Test"));
        assertEquals(cert.getSubjectX500Principal(), cert.getIssuerX500Principal());
        assertEquals("SHA256withRSA", cert.getSigAlgName());
        assertEquals(3, cert.getVersion());
        // CA:false
        assertEquals(-1, cert.getBasicConstraints());
        // ~30 year validity.
        long years = (cert.getNotAfter().getTime() - cert.getNotBefore().getTime())
                / (365L * 24 * 60 * 60 * 1000);
        assertTrue("validity years=" + years, years >= 29 && years <= 31);
    }

    @Test
    public void fingerprintFormat() throws Exception {
        KeyPair kp = SigningIdentity.generateKeyPair();
        X509Certificate cert = SigningIdentity.createSelfSignedCertificate(kp, "指纹测试");
        String fp = SigningIdentity.fingerprint(cert);
        assertTrue(fp, Pattern.matches("([0-9A-F]{2}:){31}[0-9A-F]{2}", fp));
        assertEquals(fp, SigningIdentity.fingerprint(cert));
    }

    @Test
    public void distinctKeysDistinctFingerprints() throws Exception {
        String a = SigningIdentity.fingerprint(SigningIdentity.createSelfSignedCertificate(
                SigningIdentity.generateKeyPair(), "A"));
        String b = SigningIdentity.fingerprint(SigningIdentity.createSelfSignedCertificate(
                SigningIdentity.generateKeyPair(), "A"));
        assertTrue(!a.equals(b));
    }
}
