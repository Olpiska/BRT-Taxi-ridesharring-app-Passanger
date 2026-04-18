package com.example.brttaxipassenger.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class User(
    @PrimaryKey val phone: String,
    val name: String,
    val surname: String,
    val gender: String,
    val balance: Int = 100
)

@Entity(tableName = "trips")
data class Trip(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val origin: String,
    val destination: String,
    val cost: Int,
    val timestamp: Long = System.currentTimeMillis(),
    val driverName: String? = null,
    val carPlate: String? = null,
    val driverPhone: String? = null
)

@Entity(tableName = "drivers")
data class Driver(
    @PrimaryKey val phone: String,
    val name: String,
    val brand: String,
    val model: String,
    val plate: String,
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val isAvailable: Boolean = true
)
