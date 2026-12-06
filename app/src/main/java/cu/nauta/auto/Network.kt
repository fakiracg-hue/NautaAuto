package cu.nauta.auto

import androidx.core.content.ContextCompat
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

private const val PORTAL_HOST = "secure.etecsa.net"

fun X509Certificate.sha256(): String =
    MessageDigest.getInstance("SHA-256").digest(encoded).joinToString("") { "%02X".format(it) }

private fun systemTrustManager(): X509TrustManager =
    TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        .apply { init(null as KeyStore?) }
        .trustManagers.filterIsInstance<X509TrustManager>().first()

/** Acepta lo que acepta el sistema y, además, SOLO el certificado cuya huella se fijó. */
private class PinnedTrustManager(private val pin: String?) : X509TrustManager {
    private val system = systemTrustManager()

    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
        if (pin != null && chain.firstOrNull()?.sha256() == pin) {
            chain[0].checkValidity()
            return
        }
        system.checkServerTrusted(chain, authType)
    }

    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) =
        throw CertificateException("No se usan certificados de cliente")

    override fun getAcceptedIssuers(): Array<X509Certificate> = system.acceptedIssuers
}

/** Red Wi-Fi o Ethernet, aunque Android prefiera los datos móviles. */
@Suppress("DEPRECATION")
fun localNetwork(context: Context): Network? {
    val cm = ContextCompat.getSystemService(context, ConnectivityManager::class.java)!!
    return cm.allNetworks.firstOrNull { n ->
        val c = cm.getNetworkCapabilities(n) ?: return@firstOrNull false
        !c.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
            (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
    }
}

private fun baseClient(network: Network, tm: X509TrustManager): OkHttpClient.Builder {
    val ssl = SSLContext.getInstance("TLS").apply { init(null, arrayOf(tm), null) }
    return OkHttpClient.Builder()
        .socketFactory(network.socketFactory)
        .dns(object : Dns { override fun lookup(hostname: String) = network.getAllByName(hostname).toList() })
        .sslSocketFactory(ssl.socketFactory, tm)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
}

fun buildClient(context: Context, pin: String?): OkHttpClient? {
    val network = localNetwork(context) ?: return null
    return baseClient(network, PinnedTrustManager(pin))
        // El certificado fijado puede no incluir el nombre: solo se tolera para ese certificado y host
        .hostnameVerifier { host, session ->
            HttpsURLConnection.getDefaultHostnameVerifier().verify(host, session) ||
                (host == PORTAL_HOST && pin != null &&
                    (session.peerCertificates.firstOrNull() as? X509Certificate)?.sha256() == pin)
        }
        .build()
}

/**
 * Lee la huella del certificado del portal para que el usuario la confirme.
 * El handshake se aborta siempre: no se envía ninguna petición ni dato.
 */
fun readPortalFingerprint(context: Context): String? {
    val network = localNetwork(context) ?: return null
    var found: String? = null
    val capture = object : X509TrustManager {
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
            found = chain.firstOrNull()?.sha256()
            throw CertificateException("Solo lectura de huella")
        }
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) =
            throw CertificateException()
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }
    runCatching {
        baseClient(network, capture).build()
            .newCall(okhttp3.Request.Builder().url("https://$PORTAL_HOST:8443/").build())
            .execute().close()
    }
    return found
}
