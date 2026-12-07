package com.example.core.network

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class AuthRequest(
    val email: String,
    val password: String,
    val deviceName: String = "Android"
)

@JsonClass(generateAdapter = true)
data class AuthResponse(
    val success: Boolean,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class SyncOutboxItemDto(
    val idempotencyKey: String,
    val workspaceId: String,
    val entityType: String,
    val entityId: String,
    val operation: String,
    val payloadJson: String
)

@JsonClass(generateAdapter = true)
data class SyncPushRequest(
    val deviceId: String,
    val items: List<SyncOutboxItemDto>
)

@JsonClass(generateAdapter = true)
data class SyncPushResponse(
    val success: Boolean,
    val processedCount: Int = 0,
    val conflictIds: List<String> = emptyList(),
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class SyncStatusResponse(
    val success: Boolean,
    val serverTime: Long = 0L,
    val apiVersion: String = "v1"
)

/**
 * Retrofit REST client targeting ApexMoney PHP 8.2 / MySQL 8 backend (/api/v1/).
 */
interface ApexSyncApi {
    @POST("auth/login")
    suspend fun login(@Body request: AuthRequest): Response<AuthResponse>

    @POST("auth/register")
    suspend fun register(@Body request: AuthRequest): Response<AuthResponse>

    @POST("sync/push")
    suspend fun pushOutbox(
        @Header("Authorization") bearerToken: String,
        @Body request: SyncPushRequest
    ): Response<SyncPushResponse>

    @GET("sync/status")
    suspend fun getSyncStatus(
        @Query("deviceId") deviceId: String
    ): Response<SyncStatusResponse>

    companion object {
        fun create(baseUrl: String): ApexSyncApi {
            val normalizedUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
            val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build()
            return Retrofit.Builder()
                .baseUrl(normalizedUrl)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(ApexSyncApi::class.java)
        }
    }
}
