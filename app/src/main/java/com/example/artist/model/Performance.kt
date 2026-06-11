package com.example.artist.model

import com.google.firebase.Timestamp

data class Performance(
    val performanceId: String = "",
    val artistId: String = "",
    val artistName: String = "",
    val artistImageUrl: String = "",
    val title: String = "",
    val location: String = "",
    val description: String = "",
    val performanceDate: Timestamp = Timestamp.now(),
    val price: Int = 0,
    val imageUrl: String = "",
    val region: String = "",
    val genre: String = "",
    val latitude: Double = 0.0,    // 공연 장소 위도
    val longitude: Double = 0.0    // 공연 장소 경도
)
