package com.example.artist.model

data class Artist(
    val artistId: String = "",
    val name: String = "",
    val genre: String = "",
    val bio: String = "",
    val profileImageUrl: String = "",
    val followerCount: Int = 0
)
