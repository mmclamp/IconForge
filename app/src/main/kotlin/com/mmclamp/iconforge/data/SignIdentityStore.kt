package com.mmclamp.iconforge.data

import android.content.Context
import android.util.Log
import com.mmclamp.iconforge.engine.SigningIdentity
import java.io.File
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec

/**
 * 用户持有的签名身份：首次导出时生成 RSA-2048 密钥对 + 自签证书，
 * 持久化在应用私有目录 signing/ 下，之后每次导出复用同一身份
 * （升级安装不会丢签名，符合 PLAN.md「签名身份管理」）。
 */
object SignIdentityStore {

    private const val KEY_FILE = "id_pkcs8.der"
    private const val CERT_FILE = "cert.der"

    fun loadOrCreate(context: Context): Pair<PrivateKey, X509Certificate> {
        val dir = File(context.filesDir, "signing")
        val keyFile = File(dir, KEY_FILE)
        val certFile = File(dir, CERT_FILE)
        if (keyFile.isFile && certFile.isFile) {
            try {
                return load(keyFile, certFile)
            } catch (e: Exception) {
                Log.w(TAG, "签名身份损坏，重新生成", e)
            }
        }
        val kp = SigningIdentity.generateKeyPair()
        val cert = SigningIdentity.createSelfSignedCertificate(kp, "IconForge User")
        dir.mkdirs()
        keyFile.writeBytes(kp.private.encoded)
        certFile.writeBytes(cert.encoded)
        return kp.private to cert
    }

    private fun load(keyFile: File, certFile: File): Pair<PrivateKey, X509Certificate> {
        val kf = KeyFactory.getInstance("RSA")
        val key = kf.generatePrivate(PKCS8EncodedKeySpec(keyFile.readBytes()))
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(certFile.inputStream()) as X509Certificate
        return key to cert
    }

    private val TAG = "SignIdentityStore"
}
