package org.example

import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.net.InetSocketAddress
import java.net.Proxy
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSession
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager


var trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
    override fun getAcceptedIssuers(): Array<X509Certificate> {
        return arrayOf()
    }
}
)


fun main() {

    val sslContext = SSLContext.getInstance("SSL")
    sslContext.init(null, trustAllCerts, SecureRandom())

    val newBuilder: OkHttpClient.Builder = OkHttpClient.Builder()
    newBuilder.sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
    newBuilder.hostnameVerifier { hostname: String?, session: SSLSession? -> true }

    val client: OkHttpClient = newBuilder.followRedirects(false).build()

    val meniService = ZgMeniService(client)

    val posts = meniService.fetchLocationData()

    val menies = meniService.fetchMenies()
}


class ZgMeniService(private val client: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true }

    fun fetchLocationData(): List<Post>? {
        val url = targetUrl
            .newBuilder()
            .addPathSegment("prehrana")
            .build()
        val request = Request.Builder()
            .url(url)
            .get()
            .build()

        val response = client.newCall(request).execute()
        val body = response.body?.string() ?: ""
        if (!response.isSuccessful) return null
        response.close()

        val doc = Jsoup.parse(body)
        val jsonString = doc.select("script[type=application/json]").first()?.data() ?: ""
        var posts: List<Post>? = null
        try{
            posts = json.decodeFromString<Root>(jsonString).props.pageProps.posts
        } catch (e: Exception){

        }
        return posts
    }

    fun fetchMenies(): List<MenuResponse>? {
        val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

        val today = LocalDate.now().format(dateTimeFormatter)
        val currentInstant = Clock.systemUTC().instant().toEpochMilli()

        val httpUrl: HttpUrl = targetUrl
            .newBuilder()
            .addPathSegment("wp-json")
            .addPathSegment("wp")
            .addPathSegment("v2")
            .addPathSegment("menus")
            .addQueryParameter("menu_date", today)
            .addQueryParameter("timestamp", currentInstant.toString())
            .addQueryParameter("per_page", "100")
            .build()

        val request = Request.Builder()
            .url(httpUrl)
            .get()
            .build()
        val response = client.newCall(request).execute()
        val body = response.body?.string() ?: ""
        if (!response.isSuccessful) return null
        response.close()
        var menies: List<MenuResponse>? = null
        try {
            menies = json.decodeFromString<List<MenuResponse>>(body).map {
                it.copy(id = it.meta.menuRestaurantId)
            }
        } catch (e: Exception){

        }

        return menies
    }
    companion object {
        private const val SCHEME = "https"

        val targetUrl = HttpUrl.Builder()
            .scheme(SCHEME)
            .host("www.sczg.unizg.hr")
            .build()

    }
}
