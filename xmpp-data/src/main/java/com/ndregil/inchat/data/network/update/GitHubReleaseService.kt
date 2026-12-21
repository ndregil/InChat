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

        fun createOkHttpClient(cacheDir: java.io.File? = null): OkHttpClient {
            val userAgentVersion = AppBuildInfo.versionName.trim().ifBlank { "1.0" }
            val builder = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .addInterceptor(Interceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header("Accept", "application/vnd.github+json")
                        .header("X-GitHub-Api-Version", "2022-11-28")
                        .header("User-Agent", "InChat-Android/$userAgentVersion")
                        .build()
                    chain.proceed(request)
                })
            if (cacheDir != null) {
                val httpCacheDir = java.io.File(cacheDir, "github_release_http_cache")
                builder.cache(okhttp3.Cache(httpCacheDir, 2L * 1024L * 1024L))
            }
            return builder.build()
        }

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
