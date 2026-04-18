package com.example.brttaxipassenger.workers

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.brttaxipassenger.data.ApiService
import com.example.brttaxipassenger.data.Trip
import com.example.brttaxipassenger.data.User
import com.google.gson.Gson

class SyncWorker(appContext: Context, workerParams: WorkerParameters) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val baseUrl = "http://192.168.88.169/"
        val apiService = ApiService.create(baseUrl)
        return try {
            val userJson = inputData.getString("user_json")
            if (userJson != null) {
                val user = Gson().fromJson(userJson, User::class.java)
                val response = apiService.syncUser(user)
                if (!response.isSuccessful) return Result.retry()
            }
            val tripJson = inputData.getString("trip_json")
            if (tripJson != null) {
                val trip = Gson().fromJson(tripJson, Trip::class.java)
                val response = apiService.syncTrip(trip)
                if (!response.isSuccessful) return Result.retry()
            }
            Result.success()
        } catch (e: Exception) {
            Log.e("SyncWorker", "Error: ${e.message}")
            Result.retry()
        }
    }
}
