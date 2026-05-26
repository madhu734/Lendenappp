package com.example.data

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.*
import java.util.concurrent.TimeUnit

interface PocketBaseService {
    @GET("api/collections/people/records")
    suspend fun getPeople(@Query("perPage") perPage: Int = 500): Response<Envelope<Person>>

    @POST("api/collections/people/records")
    suspend fun createPerson(@Body person: Map<String, Any?>): Response<Person>

    @PATCH("api/collections/people/records/{id}")
    suspend fun updatePerson(@Path("id") id: String, @Body body: Map<String, Any?>): Response<Person>

    @DELETE("api/collections/people/records/{id}")
    suspend fun deletePerson(@Path("id") id: String): Response<Unit>

    @GET("api/collections/transactions/records")
    suspend fun getTransactions(@Query("perPage") perPage: Int = 500): Response<Envelope<Transaction>>

    @POST("api/collections/transactions/records")
    suspend fun createTransaction(@Body transaction: Map<String, Any?>): Response<Transaction>

    @DELETE("api/collections/transactions/records/{id}")
    suspend fun deleteTransaction(@Path("id") id: String): Response<Unit>

    @GET("api/collections/personal_expenses/records")
    suspend fun getPersonalExpenses(@Query("perPage") perPage: Int = 500): Response<Envelope<PersonalExpense>>

    @POST("api/collections/personal_expenses/records")
    suspend fun createPersonalExpense(@Body expense: Map<String, Any?>): Response<PersonalExpense>

    @DELETE("api/collections/personal_expenses/records/{id}")
    suspend fun deletePersonalExpense(@Path("id") id: String): Response<Unit>
}

object PocketBaseClient {
    private const val BASE_URL = "https://efljudb.duckdns.org/"

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient by lazy {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
        OkHttpClient.Builder()
            .addInterceptor(loggingInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    val service: PocketBaseService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PocketBaseService::class.java)
    }
}
