package com.example.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object NetworkModule {
  private const val YOUTUBE_BASE_URL = "https://www.googleapis.com/"

  fun createMoshi(): Moshi =
    Moshi.Builder()
      .addLast(KotlinJsonAdapterFactory())
      .build()

  fun createOkHttpClient(): OkHttpClient {
    val logging =
      HttpLoggingInterceptor { message ->
        // Redact any API key query parameter if present so secrets never reach logs
        val sanitized = message.replace(Regex("([?&]key=)[^&\\s]+"), "$1REDACTED")
        android.util.Log.d("MindNetwork", sanitized)
      }.apply {
        level = HttpLoggingInterceptor.Level.BASIC
      }

    return OkHttpClient.Builder()
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(18, TimeUnit.SECONDS)
      .writeTimeout(12, TimeUnit.SECONDS)
      .addInterceptor(logging)
      .build()
  }

  fun createYouTubeApiService(
    okHttpClient: OkHttpClient = createOkHttpClient(),
    moshi: Moshi = createMoshi(),
  ): YouTubeApiService =
    Retrofit.Builder()
      .baseUrl(YOUTUBE_BASE_URL)
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(YouTubeApiService::class.java)

  fun isNetworkAvailable(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val active = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(active) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }
}
