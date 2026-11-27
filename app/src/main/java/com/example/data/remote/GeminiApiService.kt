package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface GeminiApiService {
  @POST("v1beta/models/{model}:generateContent")
  suspend fun generateContent(
    @Path("model") model: String,
    @Header("x-goog-api-key") apiKey: String,
    @Body request: GeminiRequest,
  ): Response<GeminiResponse>

  companion object {
    const val MODEL_NAME = "gemini-4-hydrogen"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    fun createMoshi(): Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    fun create(): GeminiApiService {
      val logging =
        HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
      val client =
        OkHttpClient.Builder()
          .connectTimeout(25, TimeUnit.SECONDS)
          .readTimeout(45, TimeUnit.SECONDS)
          .writeTimeout(25, TimeUnit.SECONDS)
          .addInterceptor(logging)
          .build()

      return Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(createMoshi()))
        .build()
        .create(GeminiApiService::class.java)
    }
  }
}
