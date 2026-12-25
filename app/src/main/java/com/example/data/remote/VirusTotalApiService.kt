package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface VirusTotalApiService {

    @GET("domains/{domain}")
    suspend fun getDomainReport(
        @Header("x-apikey") apiKey: String,
        @Path("domain") domain: String
    ): Response<VtObjectResponse>

    @GET("ip_addresses/{ip}")
    suspend fun getIpReport(
        @Header("x-apikey") apiKey: String,
        @Path("ip") ip: String
    ): Response<VtObjectResponse>

    @GET("files/{hash}")
    suspend fun getFileReport(
        @Header("x-apikey") apiKey: String,
        @Path("hash") sha256: String
    ): Response<VtObjectResponse>

    @Multipart
    @POST("files")
    suspend fun uploadFile(
        @Header("x-apikey") apiKey: String,
        @Part file: MultipartBody.Part
    ): Response<VtAnalysisSubmitResponse>

    @GET("analyses/{id}")
    suspend fun getAnalysisStatus(
        @Header("x-apikey") apiKey: String,
        @Path("id") analysisId: String
    ): Response<VtAnalysisStatusResponse>

    companion object {
        private const val BASE_URL = "https://www.virustotal.com/api/v3/"

        fun createMoshi(): Moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        fun create(moshi: Moshi = createMoshi()): VirusTotalApiService {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(45, TimeUnit.SECONDS)
                .addInterceptor(logging)
                .build()

            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(VirusTotalApiService::class.java)
        }
    }
}
