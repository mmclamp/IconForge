package com.mmclamp.iconforge.engine;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * User-held signing identity: RSA-2048 key pair plus a self-signed X.509
 * certificate built with hand-rolled DER encoding.
 *
 * <p>Android has no sun.security.x509, so the TBSCertificate is assembled
 * byte by byte:
 * <pre>
 * Certificate ::= SEQUENCE { tbsCertificate, signatureAlgorithm, signature BIT STRING }
 * TBSCertificate ::= SEQUENCE {
 *   version [0] EXPLICIT INTEGER 2 (v3),
 *   serialNumber INTEGER (16 random bytes, positive),
 *   signature AlgorithmIdentifier sha256WithRSAEncryption (1.2.840.113549.1.1.11, NULL),
 *   issuer Name (CN=commonName, UTF8String),
 *   validity SEQUENCE { notBefore, notAfter } (GeneralizedTime, 30 years),
 *   subject Name (same as issuer),
 *   subjectPublicKeyInfo (KeyPair public key getEncoded(), already DER),
 *   extensions [3] EXPLICIT SEQUENCE { basicConstraints CA:false, critical }
 * }
 * </pre>
 * The TBS bytes are signed with SHA256withRSA and the result is parsed back
 * through CertificateFactory, which also validates the encoding.
 */
public final class SigningIdentity {
    private SigningIdentity() {}

    public static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
            gen.initialize(2048, new SecureRandom());
            return gen.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("RSA 不可用", e);
        }
    }

    public static X509Certificate createSelfSignedCertificate(KeyPair kp, String commonName)
            throws Exception {
        String cn = (commonName == null || commonName.trim().isEmpty())
                ? "IconForge" : commonName.trim();

        byte[] serial = new byte[16];
        SecureRandom random = new SecureRandom();
        do {
            random.nextBytes(serial);
            serial[0] &= 0x7F; // keep INTEGER positive without a padding byte
        } while (serial[0] == 0 && serial[1] == 0);

        long now = System.currentTimeMillis();
        Date notBefore = new Date(now - 24L * 60 * 60 * 1000);
        Date notAfter = new Date(now + 30L * 365 * 24 * 60 * 60 * 1000);

        byte[] algId = algorithmIdentifier();
        byte[] name = distinguishedName(cn);

        ByteArrayOutputStream tbs = new ByteArrayOutputStream();
        // version [0] EXPLICIT INTEGER 2
        tbs.write(der(0xA0, derInteger(new byte[]{2})));
        tbs.write(derInteger(serial));
        tbs.write(algId);
        tbs.write(name); // issuer
        ByteArrayOutputStream validity = new ByteArrayOutputStream();
        validity.write(derGeneralizedTime(notBefore));
        validity.write(derGeneralizedTime(notAfter));
        tbs.write(der(0x30, validity.toByteArray()));
        tbs.write(name); // subject
        tbs.write(kp.getPublic().getEncoded()); // subjectPublicKeyInfo, already DER
        // extensions [3] EXPLICIT SEQUENCE OF Extension
        ByteArrayOutputStream ext = new ByteArrayOutputStream();
        ext.write(basicConstraintsExtension());
        tbs.write(der(0xA3, der(0x30, ext.toByteArray())));
        byte[] tbsBytes = der(0x30, tbs.toByteArray());

        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(kp.getPrivate());
        signer.update(tbsBytes);
        byte[] signature = signer.sign();

        ByteArrayOutputStream cert = new ByteArrayOutputStream();
        cert.write(tbsBytes);
        cert.write(algId);
        // BIT STRING: leading byte = number of unused bits.
        byte[] bitString = new byte[signature.length + 1];
        System.arraycopy(signature, 0, bitString, 1, signature.length);
        cert.write(der(0x03, bitString));
        byte[] certBytes = der(0x30, cert.toByteArray());

        CertificateFactory factory = CertificateFactory.getInstance("X.509");
        return (X509Certificate) factory.generateCertificate(new ByteArrayInputStream(certBytes));
    }

    /** SHA-256 fingerprint, uppercase hex, colon separated. */
    public static String fingerprint(X509Certificate c) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(c.getEncoded());
            StringBuilder sb = new StringBuilder(digest.length * 3 - 1);
            for (int i = 0; i < digest.length; i++) {
                if (i > 0) sb.append(':');
                sb.append(String.format(Locale.US, "%02X", digest[i] & 0xFF));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("计算证书指纹失败", e);
        }
    }

    // ---- DER primitives ------------------------------------------------------

    private static byte[] der(int tag, byte[] content) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(tag);
        writeLength(o, content.length);
        o.write(content);
        return o.toByteArray();
    }

    private static void writeLength(ByteArrayOutputStream o, int len) {
        if (len < 0x80) {
            o.write(len);
        } else if (len <= 0xFF) {
            o.write(0x81);
            o.write(len);
        } else if (len <= 0xFFFF) {
            o.write(0x82);
            o.write(len >>> 8);
            o.write(len);
        } else {
            o.write(0x83);
            o.write(len >>> 16);
            o.write(len >>> 8);
            o.write(len);
        }
    }

    private static byte[] derInteger(byte[] bigEndianPositive) throws IOException {
        int start = 0;
        while (start < bigEndianPositive.length - 1 && bigEndianPositive[start] == 0) start++;
        byte[] v = new byte[bigEndianPositive.length - start];
        System.arraycopy(bigEndianPositive, start, v, 0, v.length);
        if ((v[0] & 0x80) != 0) {
            byte[] padded = new byte[v.length + 1];
            System.arraycopy(v, 0, padded, 1, v.length);
            v = padded;
        }
        return der(0x02, v);
    }

    /** OID content bytes for 1.2.840.113549.1.1.11 (sha256WithRSAEncryption). */
    private static byte[] algorithmIdentifier() throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(der(0x06, new byte[]{0x2A, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xF7,
                0x0D, 0x01, 0x01, 0x0B}));
        o.write(der(0x05, new byte[0])); // NULL parameters
        return der(0x30, o.toByteArray());
    }

    /** Name ::= SEQUENCE { SET { SEQUENCE { OID 2.5.4.3, UTF8String cn } } } */
    private static byte[] distinguishedName(String cn) throws IOException {
        ByteArrayOutputStream atv = new ByteArrayOutputStream();
        atv.write(der(0x06, new byte[]{0x55, 0x04, 0x03})); // commonName
        atv.write(der(0x0C, cn.getBytes(StandardCharsets.UTF_8)));
        return der(0x30, der(0x31, der(0x30, atv.toByteArray())));
    }

    private static byte[] derGeneralizedTime(Date date) throws IOException {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyyMMddHHmmss'Z'", Locale.US);
        fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
        return der(0x18, fmt.format(date).getBytes(StandardCharsets.US_ASCII));
    }

    /** basicConstraints (2.5.29.19), critical, CA:false = empty SEQUENCE. */
    private static byte[] basicConstraintsExtension() throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(der(0x06, new byte[]{0x55, 0x1D, 0x13}));
        o.write(der(0x01, new byte[]{(byte) 0xFF})); // critical = TRUE
        o.write(der(0x04, der(0x30, new byte[0])));  // OCTET STRING wrapping SEQUENCE{}
        return der(0x30, o.toByteArray());
    }
}
