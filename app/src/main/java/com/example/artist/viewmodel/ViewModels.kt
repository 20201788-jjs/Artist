package com.example.artist.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.artist.model.*
import com.example.artist.repository.FirebaseRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

// ──────────────────────────────────────
// 로그인 / 회원가입
// ──────────────────────────────────────
class AuthViewModel : ViewModel() {
    private val repo = FirebaseRepository()

    suspend fun signIn(email: String, password: String) =
        repo.signIn(email, password)

    suspend fun signUp(email: String, password: String, name: String, userType: UserType) =
        repo.signUp(email, password, name, userType)
}

// ──────────────────────────────────────
// 메인 피드
// ──────────────────────────────────────
class FeedViewModel : ViewModel() {
    private val repo = FirebaseRepository()

    // 실시간 Flow (addSnapshotListener)
    fun getPerformanceFeedFlow(region: String = "전체", genre: String = "전체") =
        repo.getPerformanceFeedFlow(region, genre)

    fun getSubscribedPerformancesFlow(region: String = "전체", genre: String = "전체") =
        repo.getSubscribedPerformancesFlow(region, genre)

    // 기존 단발성 (구독 피드 fallback)
    suspend fun getAllPerformances(region: String = "전체", genre: String = "전체"): List<Performance> =
        repo.getPerformanceFeed(region, genre)

    suspend fun getSubscribedPerformances(region: String = "전체", genre: String = "전체"): List<Performance> {
        val fanId = repo.currentUserId ?: return emptyList()
        return repo.getSubscribedPerformances(fanId, region, genre)
    }
}

// ──────────────────────────────────────
// 예술가 탐색
// ──────────────────────────────────────
class ExploreViewModel : ViewModel() {
    private val repo = FirebaseRepository()

    // 실시간 아티스트 목록 (탐색 탭 아티스트 리스트용 — 현재는 지도로 교체됨)
    val artistList: StateFlow<List<Artist>> = repo.getArtistListFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    // 지도용: 위도/경도 있는 미래 공연 전체 조회
    suspend fun getAllPerformancesWithLocation(): List<Performance> =
        repo.getAllPerformancesWithLocation()
}

// ──────────────────────────────────────
// 예술가 프로필
// ──────────────────────────────────────
class ArtistProfileViewModel : ViewModel() {
    private val repo = FirebaseRepository()

    suspend fun getArtist(artistId: String): Artist? =
        repo.getArtist(artistId)

    // 실시간 스트림 (followerCount 즉시 반영)
    fun getArtistFlow(artistId: String) = repo.getArtistFlow(artistId)

    suspend fun getArtistPerformances(artistId: String): List<Performance> =
        repo.getMyPerformances(artistId)

    suspend fun isSubscribed(artistId: String): Boolean {
        val fanId = repo.currentUserId ?: return false
        return repo.isSubscribed(fanId, artistId)
    }

    suspend fun subscribe(artistId: String) {
        val fanId = repo.currentUserId ?: return
        repo.subscribeArtist(fanId, artistId)
    }

    suspend fun unsubscribe(artistId: String) {
        val fanId = repo.currentUserId ?: return
        repo.unsubscribeArtist(fanId, artistId)
    }
}

// ──────────────────────────────────────
// 공연 등록
// ──────────────────────────────────────
class PostViewModel : ViewModel() {
    private val repo = FirebaseRepository()

    suspend fun getCurrentUser(): User? = repo.getCurrentUser()

    suspend fun createPerformance(performance: Performance, imageUri: Uri?): Result<String> {
        // artistImageUrl을 현재 유저 프로필에서 가져와서 포함
        val userWithImage = repo.getCurrentUser()
        val perfWithArtistImage = performance.copy(
            artistImageUrl = userWithImage?.profileImageUrl ?: ""
        )

        // 1. 공연 먼저 저장해서 ID 받기
        val result = repo.createPerformance(perfWithArtistImage)
        if (result.isFailure) return result

        val performanceId = result.getOrNull()!!

        // 2. 이미지가 있으면 업로드 후 imageUrl 업데이트
        if (imageUri != null) {
            val imgResult = repo.uploadPerformanceImage(performanceId, imageUri)
            if (imgResult.isSuccess) {
                val imageUrl = imgResult.getOrNull()!!
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("performances")
                    .document(performanceId)
                    .update("imageUrl", imageUrl)
            }
        }

        return Result.success(performanceId)
    }
}

// ──────────────────────────────────────
// 마이페이지
// ──────────────────────────────────────
class MyPageViewModel : ViewModel() {
    private val repo = FirebaseRepository()

    suspend fun getCurrentUser(): User? = repo.getCurrentUser()

    fun getArtistFlow(artistId: String) = repo.getArtistFlow(artistId)

    suspend fun updateUserProfile(name: String, bio: String, genre: String): Result<Unit> =
        repo.updateUserProfile(name, bio, genre)

    suspend fun uploadProfileImage(uri: android.net.Uri): Result<String> =
        repo.uploadProfileImage(uri)

    suspend fun deleteAccount(): Result<Unit> = repo.deleteAccount()

    suspend fun reauthenticate(password: String): Result<Unit> = repo.reauthenticate(password)

    fun signOut() = repo.signOut()

    // 팬 찜한 공연 실시간 Flow (performanceId 목록)
    fun getLikedPerformanceIdsFlow(fanId: String) = repo.getLikedPerformancesFlow(fanId)

    // performanceId로 공연 단건 조회
    suspend fun getPerformance(performanceId: String) = repo.getPerformance(performanceId)
}

// ──────────────────────────────────────
// 공연 상세 + 찜하기
// ──────────────────────────────────────
class ConcertDetailViewModel : ViewModel() {
    private val repo = FirebaseRepository()

    val currentUserId: String? get() = repo.currentUserId

    suspend fun getPerformance(performanceId: String) = repo.getPerformance(performanceId)
    suspend fun isLiked(fanId: String, performanceId: String) = repo.isLiked(fanId, performanceId)
    suspend fun like(fanId: String, performanceId: String) = repo.likePerformance(fanId, performanceId)
    suspend fun unlike(fanId: String, performanceId: String) = repo.unlikePerformance(fanId, performanceId)
}
class MyConcertsViewModel : ViewModel() {
    private val repo = FirebaseRepository()

    val currentUserId: String? get() = repo.currentUserId

    suspend fun getMyPerformances(): List<Performance> {
        val uid = repo.currentUserId ?: return emptyList()
        return repo.getMyPerformances(uid)
    }

    suspend fun updatePerformance(
        performanceId: String,
        title: String,
        location: String,
        description: String,
        price: Int,
        performanceDate: com.google.firebase.Timestamp,
        imageUri: android.net.Uri?,
        latitude: Double = 0.0,
        longitude: Double = 0.0,
        region: String = "전체",
        genre: String = "전체"
    ): Result<Unit> = repo.updatePerformance(
        performanceId, title, location, description, price, performanceDate, imageUri, latitude, longitude, region, genre
    )

    suspend fun deletePerformance(performanceId: String): Result<Unit> =
        repo.deletePerformance(performanceId)
}
