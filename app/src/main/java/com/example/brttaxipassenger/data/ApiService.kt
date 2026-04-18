package com.example.brttaxipassenger.data

import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface ApiService {
    @POST("api/users")
    suspend fun syncUser(@Body user: User): Response<Unit>

    @GET("api/drivers")
    suspend fun getDrivers(): Response<List<Driver>>

    @POST("api/trips")
    suspend fun syncTrip(@Body trip: Trip): Response<Unit>

    companion object {
        fun create(baseUrl: String): ApiService {
            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ApiService::class.java)
        }
    }
}
