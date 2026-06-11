package com.example.artist.repository

import android.net.Uri
import com.example.artist.model.Artist
import com.example.artist.model.Performance
import com.example.artist.model.User
import com.example.artist.model.UserType
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirebaseRepository {

    private val auth    = FirebaseAuth.getInstance()
    private val db      = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()

    val currentUserId: String? get() = auth.currentUser?.uid

    // ──────────────────────────────────────
    // 인증
    // ──────────────────────────────────────

    suspend fun signIn(email: String, password: String): Result<Unit> {
        return try {
            auth.signInWithEmailAndPassword(email, password).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signUp(
        email: String,
        password: String,
        name: String,
        userType: UserType
    ): Result<Unit> {
        return try {
            val authResult = auth.createUserWithEmailAndPassword(email, password).await()
            val uid = authResult.user?.uid
                ?: return Result.failure(Exception("계정 생성에 실패했어요. 다시 시도해주세요."))

            val userDoc = mapOf(
                "userId"          to uid,
                "name"            to name,
                "email"           to email,
                "userType"        to userType.name,
                "profileImageUrl" to ""
            )
            db.collection("users").document(uid).set(userDoc).await()

            if (userType == UserType.ARTIST) {
                val artistDoc = mapOf(
                    "artistId"        to uid,
                    "name"            to name,
                    "genre"           to "",
                    "bio"             to "",
                    "profileImageUrl" to "",
                    "followerCount"   to 0
                )
                db.collection("artists").document(uid).set(artistDoc).await()
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOut() {
        auth.signOut()
    }

    /** 현재 유저 계정을 Firebase Auth + Firestore에서 완전히 삭제 */
    suspend fun deleteAccount(): Result<Unit> {
        return try {
            val user = auth.currentUser
                ?: return Result.failure(Exception("로그인 상태가 아닙니다."))
            val uid = user.uid

            // Auth 계정 삭제 먼저 시도 (재인증 필요 시 예외 발생)
            user.delete().await()

            // Auth 삭제 성공 후 Firestore 정리
            try {
                db.collection("users").document(uid).delete().await()
                db.collection("artists").document(uid).delete().await()
            } catch (_: Exception) {
                // Firestore 정리 실패는 무시 (Auth 삭제가 핵심)
            }

            Result.success(Unit)
        } catch (e: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
            // 재인증 필요 신호를 상위로 전달
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** 비밀번호로 재인증 */
    suspend fun reauthenticate(password: String): Result<Unit> {
        return try {
            val user  = auth.currentUser
                ?: return Result.failure(Exception("로그인 상태가 아닙니다."))
            val email = user.email
                ?: return Result.failure(Exception("이메일 정보를 가져올 수 없습니다."))
            val credential = com.google.firebase.auth.EmailAuthProvider
                .getCredential(email, password)
            user.reauthenticate(credential).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ──────────────────────────────────────
    // 유저
    // ──────────────────────────────────────

    suspend fun getCurrentUser(): User? {
        val uid = currentUserId ?: return null
        return try {
            val snapshot = db.collection("users").document(uid).get().await()
            val data = snapshot.data ?: return null
            User(
                userId          = data["userId"] as? String ?: uid,
                name            = data["name"] as? String ?: "",
                email           = data["email"] as? String ?: "",
                userType        = UserType.valueOf(data["userType"] as? String ?: "FAN"),
                profileImageUrl = data["profileImageUrl"] as? String ?: ""
            )
        } catch (e: Exception) {
            null
        }
    }

    /** 프로필 정보(이름, bio, genre) 업데이트 */
    suspend fun updateUserProfile(
        name: String,
        bio: String,
        genre: String
    ): Result<Unit> {
        return try {
            val uid = currentUserId
                ?: return Result.failure(Exception("로그인 상태가 아닙니다."))

            // users 컬렉션 업데이트
            db.collection("users").document(uid)
                .update("name", name)
                .await()

            // artists 컬렉션도 존재하면 업데이트
            val artistDoc = db.collection("artists").document(uid).get().await()
            if (artistDoc.exists()) {
                db.collection("artists").document(uid)
                    .update(mapOf("name" to name, "bio" to bio, "genre" to genre))
                    .await()
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** 프로필 이미지를 Storage에 업로드하고 Firestore에 URL 저장 */
    suspend fun uploadProfileImage(uri: Uri): Result<String> {
        return try {
            val uid = currentUserId
                ?: return Result.failure(Exception("로그인 상태가 아닙니다."))

            val ref = storage.reference.child("profile_images/$uid.jpg")
            ref.putFile(uri).await()
            val downloadUrl = ref.downloadUrl.await().toString()

            // users + artists 양쪽에 URL 저장
            db.collection("users").document(uid)
                .update("profileImageUrl", downloadUrl).await()
            val artistDoc = db.collection("artists").document(uid).get().await()
            if (artistDoc.exists()) {
                db.collection("artists").document(uid)
                    .update("profileImageUrl", downloadUrl).await()
            }

            Result.success(downloadUrl)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ──────────────────────────────────────
    // 예술가
    // ──────────────────────────────────────

    suspend fun getArtistList(): List<Artist> {
        return try {
            val snapshot = db.collection("artists").get().await()
            snapshot.documents.mapNotNull { it.toArtist() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun getArtistListFlow(): Flow<List<Artist>> = callbackFlow {
        val listener = db.collection("artists")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                trySend(snapshot.documents.mapNotNull { it.toArtist() })
            }
        awaitClose { listener.remove() }
    }

    suspend fun getArtist(artistId: String): Artist? {
        return try {
            val snapshot = db.collection("artists").document(artistId).get().await()
            snapshot.toArtist()
        } catch (e: Exception) {
            null
        }
    }

    /** 실시간 아티스트 단건 스트림 (followerCount 실시간 반영) */
    fun getArtistFlow(artistId: String): Flow<Artist?> = callbackFlow {
        val listener = db.collection("artists").document(artistId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                trySend(snapshot.toArtist())
            }
        awaitClose { listener.remove() }
    }

    // ──────────────────────────────────────
    // 공연
    // ──────────────────────────────────────

    /** 실시간 공연 피드 Flow (addSnapshotListener) — 색인 없이도 동작하는 클라이언트 필터 방식 */
    fun getPerformanceFeedFlow(region: String = "전체", genre: String = "전체"): Flow<List<Performance>> = callbackFlow {
        // whereGreaterThanOrEqualTo + whereEqualTo 복합 색인 필요 없도록
        // 전체 조회 후 클라이언트에서 날짜/지역/장르 필터링
        val listener = db.collection("performances")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) { trySend(emptyList()); return@addSnapshotListener }
                val now = com.google.firebase.Timestamp.now()
                val list = snapshot.documents.mapNotNull { it.toPerformance() }
                    .filter { it.performanceDate.seconds >= now.seconds }
                    .filter { region == "전체" || it.region == region }
                    .filter { genre  == "전체" || it.genre  == genre  }
                    .sortedBy { it.performanceDate.seconds }
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    /** 실시간 구독 공연 Flow */
    fun getSubscribedPerformancesFlow(region: String = "전체", genre: String = "전체"): Flow<List<Performance>> = callbackFlow {
        val fanId = currentUserId
        if (fanId == null) { trySend(emptyList()); close(); return@callbackFlow }

        // 1단계: 구독 목록을 suspend로 한 번 가져옴
        val artistIds = try {
            db.collection("subscriptions")
                .whereEqualTo("fanId", fanId)
                .get().await()
                .documents.mapNotNull { it.getString("artistId") }
        } catch (_: Exception) {
            emptyList()
        }

        if (artistIds.isEmpty()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        // 2단계: 해당 아티스트들의 공연을 addSnapshotListener로 실시간 감시
        val listener = db.collection("performances")
            .whereIn("artistId", artistIds.take(10))
            .addSnapshotListener { perfSnapshot, error ->
                if (error != null || perfSnapshot == null) {
                    android.util.Log.e("Repository", "구독 공연 스냅샷 오류: ${error?.message}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val now = com.google.firebase.Timestamp.now()
                val list = perfSnapshot.documents
                    .mapNotNull { it.toPerformance() }
                    .filter { it.performanceDate.seconds >= now.seconds }
                    .filter { region == "전체" || it.region == region }
                    .filter { genre  == "전체" || it.genre  == genre  }
                    .sortedBy { it.performanceDate.seconds }
                trySend(list)
            }

        awaitClose { listener.remove() }
    }

    suspend fun getPerformanceFeed(region: String = "전체", genre: String = "전체"): List<Performance> {        val now = Timestamp.now()
        return try {
            val performances = try {
                var query: com.google.firebase.firestore.Query =
                    db.collection("performances")
                        .whereGreaterThanOrEqualTo("performanceDate", now)

                if (region != "전체") query = query.whereEqualTo("region", region)
                if (genre  != "전체") query = query.whereEqualTo("genre",  genre)

                query.get().await()
                    .documents.mapNotNull { it.toPerformance() }
                    .sortedBy { it.performanceDate.seconds }
            } catch (_: Exception) {
                // 색인 미생성 폴백: 전체 조회 후 클라이언트 필터링
                db.collection("performances").get().await()
                    .documents.mapNotNull { it.toPerformance() }
                    .filter { it.performanceDate.seconds >= now.seconds }
                    .filter { region == "전체" || it.region == region }
                    .filter { genre  == "전체" || it.genre  == genre  }
                    .sortedBy { it.performanceDate.seconds }
            }
            fillArtistImages(performances)
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun getSubscribedPerformances(fanId: String, region: String = "전체", genre: String = "전체"): List<Performance> {
        val now = Timestamp.now()
        return try {
            val subSnapshot = db.collection("subscriptions")
                .whereEqualTo("fanId", fanId)
                .get().await()
            val artistIds = subSnapshot.documents.mapNotNull { it.getString("artistId") }
            if (artistIds.isEmpty()) return emptyList()

            val performances = artistIds.chunked(10).flatMap { chunk ->
                db.collection("performances")
                    .whereIn("artistId", chunk)
                    .whereGreaterThanOrEqualTo("performanceDate", now)
                    .get().await()
                    .documents.mapNotNull { it.toPerformance() }
            }
            .filter { region == "전체" || it.region == region }
            .filter { genre  == "전체" || it.genre  == genre  }
            .sortedBy { it.performanceDate.seconds }

            fillArtistImages(performances)
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** 지도용 전체 공연 조회 (위도/경도가 있는 것만, 날짜 무관) */
    suspend fun getAllPerformancesWithLocation(): List<Performance> {
        return try {
            db.collection("performances")
                .get().await()
                .documents.mapNotNull { it.toPerformance() }
                .filter { it.latitude != 0.0 && it.longitude != 0.0 }
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** performanceId로 단건 조회 (상세 페이지용) */
    suspend fun getPerformance(performanceId: String): Performance? {
        return try {
            val doc = db.collection("performances").document(performanceId).get().await()
            doc.toPerformance()
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getMyPerformances(artistId: String): List<Performance> {
        return try {
            // whereEqualTo + orderBy 복합 쿼리는 Firestore 색인이 필요하므로
            // whereEqualTo만 사용하고 클라이언트에서 정렬
            val snapshot = db.collection("performances")
                .whereEqualTo("artistId", artistId)
                .get().await()
            snapshot.documents.mapNotNull { it.toPerformance() }
                .sortedByDescending { it.performanceDate.seconds }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun createPerformance(performance: Performance): Result<String> {
        return try {
            val ref = db.collection("performances").document()
            val withId = performance.copy(performanceId = ref.id)
            ref.set(withId).await()
            Result.success(ref.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 공연 수정 — 소유자 검증 후 업데이트
     * Firestore에서 원본 문서의 artistId와 현재 로그인 UID를 대조해 일치할 때만 수정
     */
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
    ): Result<Unit> {
        return try {
            val uid = currentUserId ?: return Result.failure(Exception("로그인 상태가 아닙니다."))
            val doc = db.collection("performances").document(performanceId).get().await()
            val ownerArtistId = doc.getString("artistId") ?: return Result.failure(Exception("공연 정보를 찾을 수 없습니다."))
            if (ownerArtistId != uid) return Result.failure(Exception("수정 권한이 없습니다."))

            val imageUrl: String = if (imageUri != null) {
                val ref = storage.reference.child("performances/$performanceId/poster.jpg")
                ref.putFile(imageUri).await()
                ref.downloadUrl.await().toString()
            } else doc.getString("imageUrl") ?: ""

            db.collection("performances").document(performanceId)
                .update(mapOf(
                    "title"           to title,
                    "location"        to location,
                    "description"     to description,
                    "price"           to price,
                    "performanceDate" to performanceDate,
                    "imageUrl"        to imageUrl,
                    "latitude"        to latitude,
                    "longitude"       to longitude,
                    "region"          to region,
                    "genre"           to genre
                )).await()
            Result.success(Unit)
        } catch (e: Exception) { Result.failure(e) }
    }

    /**
     * 공연 삭제 — 소유자 검증 후 삭제
     */
    suspend fun deletePerformance(performanceId: String): Result<Unit> {
        return try {
            val uid = currentUserId
                ?: return Result.failure(Exception("로그인 상태가 아닙니다."))

            val doc = db.collection("performances").document(performanceId).get().await()
            val ownerArtistId = doc.getString("artistId")
                ?: return Result.failure(Exception("공연 정보를 찾을 수 없습니다."))

            if (ownerArtistId != uid) {
                return Result.failure(Exception("삭제 권한이 없습니다."))
            }

            db.collection("performances").document(performanceId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadPerformanceImage(perfId: String, uri: Uri): Result<String> {
        return try {
            val ref = storage.reference.child("performances/$perfId/poster.jpg")
            ref.putFile(uri).await()
            val downloadUrl = ref.downloadUrl.await().toString()
            Result.success(downloadUrl)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ──────────────────────────────────────
    // 구독
    // ──────────────────────────────────────

    suspend fun isSubscribed(fanId: String, artistId: String): Boolean {
        return try {
            val snapshot = db.collection("subscriptions")
                .whereEqualTo("fanId", fanId)
                .whereEqualTo("artistId", artistId)
                .get().await()
            !snapshot.isEmpty
        } catch (e: Exception) {
            false
        }
    }

    suspend fun subscribeArtist(fanId: String, artistId: String) {
        try {
            val docId = "${fanId}_${artistId}"
            db.collection("subscriptions")
                .document(docId)
                .set(mapOf("fanId" to fanId, "artistId" to artistId))
                .await()
            db.collection("artists").document(artistId)
                .update("followerCount", FieldValue.increment(1))
                .await()
        } catch (_: Exception) { }
    }

    suspend fun unsubscribeArtist(fanId: String, artistId: String) {
        try {
            val docId = "${fanId}_${artistId}"
            db.collection("subscriptions").document(docId).delete().await()
            db.collection("artists").document(artistId)
                .update("followerCount", FieldValue.increment(-1))
                .await()
        } catch (_: Exception) { }
    }

    // ──────────────────────────────────────
    // 찜하기 (likes)
    // ──────────────────────────────────────

    suspend fun likePerformance(fanId: String, performanceId: String) {
        try {
            val docId = "${fanId}_${performanceId}"
            db.collection("likes").document(docId)
                .set(mapOf("fanId" to fanId, "performanceId" to performanceId))
                .await()
        } catch (_: Exception) { }
    }

    suspend fun unlikePerformance(fanId: String, performanceId: String) {
        try {
            val docId = "${fanId}_${performanceId}"
            db.collection("likes").document(docId).delete().await()
        } catch (_: Exception) { }
    }

    suspend fun isLiked(fanId: String, performanceId: String): Boolean {
        return try {
            val docId = "${fanId}_${performanceId}"
            db.collection("likes").document(docId).get().await().exists()
        } catch (e: Exception) { false }
    }

    fun getLikedPerformancesFlow(fanId: String): kotlinx.coroutines.flow.Flow<List<Performance>> = callbackFlow {
        val listener = db.collection("likes")
            .whereEqualTo("fanId", fanId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) { trySend(emptyList()); return@addSnapshotListener }
                val perfIds = snapshot.documents.mapNotNull { it.getString("performanceId") }
                // 각 performanceId로 Performance 조회는 외부에서 처리
                trySend(snapshot.documents.mapNotNull { doc ->
                    val pid = doc.getString("performanceId") ?: return@mapNotNull null
                    Performance(performanceId = pid) // ID만 담아 반환, 상세는 ViewModel에서 fetch
                })
            }
        awaitClose { listener.remove() }
    }

    /**
     * artistImageUrl이 빈 공연에 대해 artists 컬렉션에서 프로필 이미지를 채워 반환
     * 기존에 저장된 공연 데이터에 artistImageUrl이 없을 때 사용
     */
    private suspend fun fillArtistImages(performances: List<Performance>): List<Performance> {
        // 이미지가 없는 공연의 artistId만 추려서 한 번에 조회
        val missingIds = performances
            .filter { it.artistImageUrl.isEmpty() }
            .map { it.artistId }
            .toSet()

        if (missingIds.isEmpty()) return performances

        // artistId → profileImageUrl 캐시 맵 구성
        val imageMap = mutableMapOf<String, String>()
        missingIds.chunked(10).forEach { chunk ->
            try {
                db.collection("artists")
                    .whereIn("artistId", chunk)
                    .get().await()
                    .documents.forEach { doc ->
                        val id  = doc.getString("artistId") ?: doc.id
                        val url = doc.getString("profileImageUrl") ?: ""
                        if (url.isNotEmpty()) imageMap[id] = url
                    }
            } catch (_: Exception) { }
        }

        return performances.map { perf ->
            if (perf.artistImageUrl.isEmpty() && imageMap.containsKey(perf.artistId)) {
                perf.copy(artistImageUrl = imageMap[perf.artistId]!!)
            } else {
                perf
            }
        }
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.toArtist(): Artist? {
        val data = data ?: return null
        return try {
            Artist(
                artistId        = data["artistId"] as? String ?: id,
                name            = data["name"] as? String ?: "",
                genre           = data["genre"] as? String ?: "",
                bio             = data["bio"] as? String ?: "",
                profileImageUrl = data["profileImageUrl"] as? String ?: "",
                followerCount   = (data["followerCount"] as? Long)?.toInt() ?: 0
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.toPerformance(): Performance? {
        val data = data ?: return null
        return try {
            val price: Int = when {
                data.containsKey("price") -> (data["price"] as? Long)?.toInt() ?: 0
                data["isFree"] as? Boolean == false -> 1000
                else -> 0
            }
            Performance(
                performanceId   = data["performanceId"] as? String ?: id,
                artistId        = data["artistId"] as? String ?: "",
                artistName      = data["artistName"] as? String ?: "",
                artistImageUrl  = data["artistImageUrl"] as? String ?: "",
                title           = data["title"] as? String ?: "",
                location        = data["location"] as? String ?: "",
                description     = data["description"] as? String ?: "",
                performanceDate = data["performanceDate"] as? Timestamp ?: Timestamp.now(),
                price           = price,
                imageUrl        = data["imageUrl"] as? String ?: "",
                region          = data["region"] as? String ?: "",
                genre           = data["genre"] as? String ?: "",
                latitude        = data["latitude"] as? Double ?: 0.0,
                longitude       = data["longitude"] as? Double ?: 0.0
            )
        } catch (e: Exception) {
            null
        }
    }
}
