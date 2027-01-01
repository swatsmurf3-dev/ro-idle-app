package roidle.app

import android.content.Context
import android.os.Build
import android.sun.security.x509.AlgorithmId
import android.sun.security.x509.CertificateAlgorithmId
import android.sun.security.x509.CertificateIssuerName
import android.sun.security.x509.CertificateSerialNumber
import android.sun.security.x509.CertificateSubjectName
import android.sun.security.x509.CertificateValidity
import android.sun.security.x509.CertificateVersion
import android.sun.security.x509.CertificateX509Key
import android.sun.security.x509.X500Name
import android.sun.security.x509.X509CertImpl
import android.sun.security.x509.X509CertInfo
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import java.io.File
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date

/**
 * La identidad de este celular ante la tablet (su llave y certificado de ADB, guardados solo en la app) y la conexión.
 * Con esa llave emparejada se controla toda la tablet: por eso no sale de los archivos privados de la app.
 */
class AdbDeTablet(context: Context) : AbsAdbConnectionManager() {
    private val llave: PrivateKey
    private val certificado: Certificate

    init {
        setApi(Build.VERSION.SDK_INT)
        val fLlave = File(context.filesDir, "adb_llave")
        val fCert = File(context.filesDir, "adb_certificado")
        if (fLlave.exists() && fCert.exists()) {
            llave = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(fLlave.readBytes()))
            certificado = fCert.inputStream().use { CertificateFactory.getInstance("X.509").generateCertificate(it) }
        } else {
            val par = KeyPairGenerator.getInstance("RSA").apply { initialize(2048, SecureRandom()) }.generateKeyPair()
            llave = par.private
            val algoritmo = "SHA512withRSA"
            val nombre = X500Name("CN=RO Idle")
            val desde = Date(System.currentTimeMillis() - 86_400_000)
            val hasta = Date(System.currentTimeMillis() + 10L * 365 * 86_400_000)
            val info = X509CertInfo()
            info.set("version", CertificateVersion(2))
            info.set("serialNumber", CertificateSerialNumber(SecureRandom().nextInt(Int.MAX_VALUE)))
            info.set("algorithmID", CertificateAlgorithmId(AlgorithmId.get(algoritmo)))
            info.set("subject", CertificateSubjectName(nombre))
            info.set("key", CertificateX509Key(par.public))
            info.set("validity", CertificateValidity(desde, hasta))
            info.set("issuer", CertificateIssuerName(nombre))
            val cert = X509CertImpl(info)
            cert.sign(llave, algoritmo)
            certificado = cert
            fLlave.writeBytes(llave.encoded)
            fCert.writeBytes(cert.encoded)
        }
    }

    override fun getPrivateKey(): PrivateKey = llave
    override fun getCertificate(): Certificate = certificado
    override fun getDeviceName(): String = "RO Idle"
}
