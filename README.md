# Artist — 독립 예술가 홍보 앱

독립 예술가와 팬을 연결하는 Android 모바일 앱입니다.  
아티스트는 공연 공지를 올리고, 팬은 관심 아티스트를 구독하며 공연 일정을 실시간으로 확인할 수 있습니다.

---

## 핵심 기능

| 기능 | 설명 |
|------|------|
| 회원가입 / 로그인 | Firebase Auth 이메일 인증, 아티스트 / 팬 계정 분리 |
| 공연 피드 | Firestore 실시간 공연 목록, 지역·장르 필터, 구독 아티스트 탭 |
| 아티스트 검색 | 전체 아티스트 실시간 목록, 이름·장르 키워드 검색 |
| 지도 | GPS 현위치 표시, 공연 장소 마커, 클릭 시 상세 이동 |
| 공연 상세 | 공연 정보, Google Maps 마커, 찜하기 / 찜 취소 |
| 공연 공지 등록 | 아티스트 전용, 포스터 이미지 업로드, 날짜·지역·장르·좌표 입력 |
| 내 공연 관리 | 아티스트 전용, 공연 수정 / 삭제 (소유자 검증) |
| 찜한 공연 | 팬·아티스트 모두 사용 가능, 별도 화면에서 전체 목록 확인 |
| 마이페이지 | 프로필 수정, 기본 지역 설정, 구독자 수 실시간 표시 |

---

## 기술 스택 (레이어별)

### 1. UI 레이어

| 항목 | 사용 기술 |
|------|----------|
| UI 프레임워크 | XML View + **ViewBinding** |
| 레이아웃 | `ConstraintLayout`, `LinearLayout`, `ScrollView`, `SwipeRefreshLayout` |
| 목록 | `RecyclerView` + `ListAdapter` (DiffUtil) |
| 필터 | `ChipGroup` + `Chip` — 지역(18개) / 장르(9개) 가로 스크롤 |
| 탭 | `TabLayout` — 전체 공연 / 구독중인 예술가 |
| 네비게이션 바 | `BottomNavigationView` (5탭) |
| 다이얼로그 | `AlertDialog`, `DatePickerDialog`, `TimePickerDialog` |
| 머티리얼 | `MaterialButton`, `TextInputLayout`, `TextInputEditText` |
| 이미지 로딩 | **Glide** |
| 상태 수신 | `StateFlow.collectLatest` + `repeatOnLifecycle(STARTED)` |

### 2. 아키텍처 레이어

| 항목 | 사용 기술 |
|------|----------|
| 패턴 | **MVVM** (Model – View – ViewModel) |
| ViewModel | `androidx.lifecycle.ViewModel` — 화면별 분리 |
| Repository | `FirebaseRepository` — 모든 데이터 접근 단일 진입점 |
| DI | 수동 DI — ViewModel 내부에서 Repository 직접 생성 |

### 3. 데이터 레이어

| 항목 | 사용 기술 |
|------|----------|
| 원격 DB | **Firebase Firestore** (NoSQL 실시간) |
| 인증 | **Firebase Auth** (이메일 / 비밀번호) |
| 파일 저장소 | **Firebase Storage** (프로필 이미지, 공연 포스터) |
| 로컬 저장소 | **SharedPreferences** — 기본 지역 설정 영속화 |

### 4. 비동기 처리

| 항목 | 사용 기술 |
|------|----------|
| 기본 | **Kotlin Coroutines** (`viewModelScope`, `lifecycleScope`) |
| 실시간 스트림 | Firestore `addSnapshotListener` → `callbackFlow` → `Flow` |
| 상태 홀더 | **`StateFlow`** |
| 수명주기 연동 | `repeatOnLifecycle(Lifecycle.State.STARTED)` |
| Firebase Task | `kotlinx-coroutines-play-services` (`await()` 확장함수) |

### 5. 내비게이션

| 항목 | 사용 기술 |
|------|----------|
| 프레임워크 | **Jetpack Navigation Component** |
| 호스트 | `NavHostFragment` |
| 컨트롤러 | `NavController` (`findNavController()`) |
| 인자 전달 | **Safe Args** 플러그인 (타입 안전 Fragment 간 인자 전달) |
| 백스택 | `NavOptions` + `popUpTo` — 탭 전환 시 백스택 초기화 |

### 6. 지도

| 항목 | 사용 기술 |
|------|----------|
| 지도 렌더링 | **Google Maps SDK for Android** (`SupportMapFragment`) |
| 위치 서비스 | **FusedLocationProviderClient** |
| API 키 관리 | `local.properties` → `manifestPlaceholders` 주입 (Git 미포함) |

### 7. 빌드 / 기타

| 항목 | 사용 기술 |
|------|----------|
| 언어 | Kotlin 1.9.24 |
| 빌드 시스템 | Gradle Kotlin DSL (`build.gradle.kts`) |
| 버전 관리 | `libs.versions.toml` (Version Catalog) |
| 최소 SDK | API 24 (Android 7.0) |
| 타겟 SDK | API 35 |

---

## 프로젝트 구조

```
app/src/main/java/com/example/artist/
├── MainActivity.kt                     # 5탭 하단 네비게이션 + 백스택 관리
├── model/
│   ├── UserType.kt                     # ARTIST / FAN enum
│   ├── User.kt
│   ├── Artist.kt
│   └── Performance.kt                  # price, region, genre, lat/lng 포함
├── repository/
│   └── FirebaseRepository.kt           # Firebase 전체 CRUD + 실시간 Flow
├── viewmodel/
│   └── ViewModels.kt                   # 모든 ViewModel 통합
└── ui/
    ├── auth/
    │   ├── LoginFragment.kt
    │   └── RegisterFragment.kt
    ├── feed/
    │   ├── FeedFragment.kt             # 공연 탭 — 실시간 피드, ChipGroup 필터, 탭
    │   └── PerformanceAdapter.kt
    ├── search/
    │   └── SearchFragment.kt           # 검색 탭 — 아티스트 목록 + 이름/장르 검색
    ├── map/
    │   └── MapFragment.kt              # 지도 탭 — GPS + 공연 마커
    ├── board/
    │   └── BoardFragment.kt            # 게시판 탭 (준비 중)
    ├── concert/
    │   └── ConcertDetailFragment.kt    # 공연 상세 + 지도 마커 + 찜하기
    ├── profile/
    │   └── ArtistProfileFragment.kt    # 아티스트 프로필 + 구독/구독 취소
    ├── post/
    │   └── PostPerformanceFragment.kt  # 공연 공지 등록
    ├── explore/
    │   └── ExploreFragment.kt          # (레거시)
    └── mypage/
        ├── MyPageFragment.kt           # 마이페이지 — 팬/아티스트 분기
        ├── MyConcertsFragment.kt       # 내 공연 관리 (수정/삭제)
        └── LikedConcertsFragment.kt    # 찜한 공연 목록
```

---

## 하단 탭 구조

| 탭 | Fragment | 기능 |
|----|----------|------|
| 공연 | `FeedFragment` | 실시간 공연 피드, 지역·장르 필터, 구독 탭 |
| 검색 | `SearchFragment` | 아티스트 검색 |
| 지도 | `MapFragment` | GPS + 공연 마커 탐색 |
| 게시판 | `BoardFragment` | 준비 중 |
| 마이페이지 | `MyPageFragment` | 프로필·설정·찜한 공연 |

---

## Firestore 컬렉션 구조

| 컬렉션 | 주요 필드 |
|--------|----------|
| `users` | userId, name, email, userType, profileImageUrl |
| `artists` | artistId, name, genre, bio, profileImageUrl, followerCount |
| `performances` | performanceId, artistId, artistName, title, location, description, performanceDate, price, imageUrl, region, genre, latitude, longitude |
| `subscriptions` | fanId, artistId |
| `likes` | fanId, performanceId |

---

## 주요 기능 상세

### 인증
- Firebase Auth 이메일/비밀번호 회원가입·로그인
- 회원가입 시 계정 유형(아티스트/팬) 선택
- 아티스트 가입 시 `users` + `artists` 컬렉션 자동 생성
- 재인증 후 회원 탈퇴 (Auth + Firestore 완전 삭제)

### 공연 탭
- Firestore `addSnapshotListener` 기반 실시간 피드
- 지역(18개) / 장르(9개) ChipGroup 가로 스크롤 필터
- **전체 공연** / **구독중인 예술가** 탭 전환
- 과거 공연 자동 숨김 (클라이언트 날짜 필터)
- SwipeRefresh 지원

### 검색 탭
- 아티스트 전체 목록 실시간 표시
- 흰 검색창 어디를 눌러도 키보드 바로 활성화 (`iconifiedByDefault="false"`)
- 이름·장르 실시간 키워드 필터링

### 지도 탭
- GPS 권한 허용 시 현재 위치 파란 점 표시
- 위도/경도가 등록된 공연 전체를 빨간 마커로 표시
- 마커 클릭 → InfoWindow(제목·아티스트) + 하단 카드
- 카드 또는 InfoWindow 클릭 → 공연 상세 이동

### 공연 상세
- 제목, 아티스트, 날짜, 장소, 가격, 설명 표시
- 좌표가 있는 경우 Google Maps 마커 표시
- 찜하기 / 찜 취소 (`likes` 컬렉션 실시간 토글)

### 공연 공지 등록 (아티스트)
- 포스터 이미지 → Firebase Storage 업로드
- DatePickerDialog + TimePickerDialog 날짜 선택
- 날짜 미선택 시 등록 시각 +1시간 자동 설정 (과거 날짜 등록 방지)
- 지역·장르 Spinner 선택
- 위도·경도 직접 입력 (Google Maps 좌표 연동)

### 내 공연 관리 (아티스트)
- 내가 등록한 공연 목록 표시
- 공연 수정: 제목·장소·설명·가격·날짜·이미지·위도·경도·지역·장르
- Spinner 선택값 즉시 변수 저장 (`onItemSelectedListener`) — AlertDialog 콜백 타이밍 이슈 방지
- 공연 삭제 (Firestore 소유자 검증 후 처리)

### 마이페이지
버튼 순서: 프로필 수정 → 찜한 공연 → 공연 공지 올리기 → 내 공연 관리 → 기본 지역 설정

**아티스트 계정**
- 프로필 이미지 변경 (Storage `profile_images/`)
- 이름·한줄소개·장르 수정
- 실시간 구독자 수 표시
- 공연 공지 올리기 / 내 공연 관리 버튼
- 찜한 공연 버튼

**팬 계정**
- 프로필 수정
- 찜한 공연 버튼
- 기본 지역 설정 → SharedPreferences 저장 → 공연 탭 기본 필터 적용

### 찜한 공연 (팬·아티스트 공통)
- 마이페이지에서 버튼으로 이동
- 전용 화면(`LikedConcertsFragment`)에서 찜한 공연 전체 목록 표시
- Firestore `likes` Flow 실시간 반영

### 아티스트 프로필
- 이름·장르·한줄소개·구독자 수 실시간 표시 (`addSnapshotListener`)
- 공연 일정 목록
- 구독 / 구독 취소 (`followerCount` 즉시 반영)

---

## Google Maps 설정

1. `local.properties`에 키 저장:
```
MAPS_API_KEY=YOUR_API_KEY
```
2. `app/build.gradle.kts`에서 `manifestPlaceholders["MAPS_API_KEY"]`로 주입
3. `AndroidManifest.xml`에서 `${MAPS_API_KEY}`로 참조

> `local.properties`는 `.gitignore`에 포함되어 Git에 커밋되지 않습니다.

---

## Firebase 보안 규칙 (배포 전 필수)

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{userId} {
      allow read, write: if request.auth.uid == userId;
    }
    match /performances/{doc} {
      allow read: if true;
      allow write: if request.auth != null
        && request.auth.uid == resource.data.artistId;
    }
    match /subscriptions/{doc} {
      allow read, write: if request.auth != null;
    }
    match /likes/{doc} {
      allow read, write: if request.auth != null;
    }
  }
}
```

---

## 알려진 버그 수정 이력

| 증상 | 원인 | 수정 내용 |
|------|------|----------|
| AndroidManifest.xml 파싱 오류 | 파일 첫 줄에 한글 텍스트(`왜`) 포함 | 불필요한 텍스트 제거 |
| 구독 탭 무한 로딩 | `whereIn` + `whereGreaterThanOrEqualTo` 복합 색인 미생성으로 쿼리 실패 | `whereGreaterThanOrEqualTo` 제거, 클라이언트 날짜 필터로 대체 |
| 구독 탭 공연 미표시 | 동일 복합 색인 문제 | `whereIn` 단독 쿼리 후 클라이언트 필터링 |
| 검색창 키보드 미활성 | `SearchView` 기본값 iconified | `iconifiedByDefault="false"` 추가 |
| 공연 등록 후 피드 미표시 | 날짜 미선택 시 앱 시작 시각이 기본값 → 과거 날짜로 등록 | 날짜 미선택 시 현재 시각 +1시간 자동 설정 |
| 공연 수정 후 필터 미반영 | AlertDialog `setPositiveButton` 콜백 시점에 Spinner `selectedItem` null 반환 | `onItemSelectedListener`로 선택값 변수에 즉시 저장 |
| 지도 탭 회색 칸 | 지도 준비와 데이터 로드 async 완료 순서 불일치 | `dataLoaded` / `mapReady` 플래그로 동기화 |
