package app.pokihelp

import android.content.Context
import app.pokihelp.core.data.DataRepository
import app.pokihelp.core.data.OkHttpFetcher
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/** Manual dependency wiring for the whole app. */
class AppContainer(context: Context) {
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val repository = DataRepository(
        bundled = { context.assets.open("champions.json").bufferedReader().use { it.readText() } },
        dir = File(context.filesDir, "data"),
        fetcher = OkHttpFetcher(http),
        url = BuildConfig.DATA_URL,
    )
}
