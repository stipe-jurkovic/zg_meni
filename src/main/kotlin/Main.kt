package org.example

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSession
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager


var trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
    override fun getAcceptedIssuers(): Array<X509Certificate> {
        return arrayOf() }
}
)


fun main() {
    val json = Json { ignoreUnknownKeys = true }

    val sslContext = SSLContext.getInstance("SSL")
    sslContext.init(null, trustAllCerts, SecureRandom())

    val newBuilder: OkHttpClient.Builder = OkHttpClient.Builder()
    newBuilder.sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
    newBuilder.hostnameVerifier { hostname: String?, session: SSLSession? -> true }

    val client: OkHttpClient = newBuilder.followRedirects(false).build()

    val request = Request.Builder()
        .url("https://www.sczg.unizg.hr/prehrana")
        .get()
        .build()

    val response = client.newCall(request).execute()
    val body = response.body?.string() ?: ""
    response.close()

    val doc = Jsoup.parse(body)
    val jsonString = doc.select("script[type=application/json]").first()?.data() ?: ""
    val root = json.decodeFromString<Root>(jsonString)
    val posts = root.props.pageProps.posts

    val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    val today = LocalDate.now().format(dateTimeFormatter)
    val currentInstant = Clock.systemUTC().instant().toEpochMilli()

    print(currentInstant)

    val httpUrl: HttpUrl = HttpUrl.Builder()
        .scheme("https")
        .host("www.sczg.unizg.hr")
        .addPathSegment("wp-json")
        .addPathSegment("wp")
        .addPathSegment("v2")
        .addPathSegment("menus")
        .addQueryParameter("menu_date", today)
        .addQueryParameter("timestamp", currentInstant.toString())
        .addQueryParameter("per_page", "100")
        .build()

    val request2 = Request.Builder()
        .url(httpUrl)
        .get()
        .build()
    val response2 = client.newCall(request2).execute()
    val body2 = response2.body?.string() ?: ""
    val responseSorted = json.decodeFromString<List<MenuResponse>>(body2)

}