package ro.tudoras11.mindscroll.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.inject.Inject

class ContentApi @Inject constructor(private val client: OkHttpClient) {
    suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url).build()).execute().use {
            if (!it.isSuccessful) throw IOException("HTTP ${it.code} pentru $url")
            it.body!!.string()
        }
    }
}
