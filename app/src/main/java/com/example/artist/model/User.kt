package com.example.artist.model

data class User(
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val userType: UserType = UserType.FAN,
    val profileImageUrl: String = ""
)
