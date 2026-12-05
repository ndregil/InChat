package com.ndregil.inchat.data.network.update

import com.ndregil.inchat.core.AppBuildInfo
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import java.util.concurrent.TimeUnit

interface GitHubReleaseService {
    @GET("repos/ndregil/InChat/releases/latest")
    suspend fun getLatestRelease(): GitHubReleaseDto

    companion object {
        const val BASE_URL = "https://api.github.com/"

        fun createMoshi(): Moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        fun createOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(Interceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "InChat-Android/${AppBuildInfo.versionName}")
                    .build()
                chain.proceed(request)
            })
            .build()

        fun create(
            baseUrl: String = BASE_URL,
            okHttpClient: OkHttpClient = createOkHttpClient(),
            moshi: Moshi = createMoshi()
        ): GitHubReleaseService {
            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(GitHubReleaseService::class.java)
        }
    }
}
