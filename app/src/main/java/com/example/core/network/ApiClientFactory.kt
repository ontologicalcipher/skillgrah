package com.example.core.network

import com.example.core.security.SecureTokenStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class ApiClientFactory(
    private val tokenStore: SecureTokenStore,
    private val onUnauthorized: () -> Unit
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    @Volatile
    private var cachedBaseUrl: String = ""
    @Volatile
    private var cachedApi: SkillgrahApi? = null

    fun createOrNull(): SkillgrahApi? {
        val raw = tokenStore.getServerBaseUrl()
        if (raw.isBlank() || !tokenStore.isValidServerUrl(raw)) return null
        val normalized = if (raw.endsWith("/")) raw else "$raw/"
        val existing = cachedApi
        if (existing != null && cachedBaseUrl == normalized) return existing

        val authAndHeaderInterceptor = Interceptor { chain ->
            val builder = chain.request().newBuilder()
                .header("Accept", "application/json")
            val token = tokenStore.getToken()
            if (!token.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $token")
            }
            val response = chain.proceed(builder.build())
            if (response.code == 401 && !token.isNullOrBlank()) {
                tokenStore.clearToken()
                onUnauthorized()
            }
            response
        }

        val okHttp = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(18, TimeUnit.SECONDS)
            .addInterceptor(authAndHeaderInterceptor)
            .build()

        val api = Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(SkillgrahApi::class.java)

        cachedBaseUrl = normalized
        cachedApi = api
        return api
    }

    fun invalidate() {
        cachedBaseUrl = ""
        cachedApi = null
    }

    fun moshi(): Moshi = moshi
}
