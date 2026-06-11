package com.example.artist

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.example.artist.databinding.ActivityMainBinding
import com.google.firebase.auth.FirebaseAuth

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    // 하단 탭 루트 Fragment ID 목록
    private val tabRoots = setOf(
        R.id.feedFragment,
        R.id.searchFragment,
        R.id.mapFragment,
        R.id.boardFragment,
        R.id.myPageFragment
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController

        // 하단 네비게이션 연결 (기본 동작 먼저)
        binding.bottomNav.setupWithNavController(navController)

        // 탭 클릭 시 백스택을 모두 비우고 해당 탭 루트로 이동
        // → 공연/탐색에서 프로필로 들어간 후 다른 탭 눌러도 항상 탭 기본 화면으로 복귀
        binding.bottomNav.setOnItemSelectedListener { item ->
            if (item.itemId in tabRoots) {
                val navOptions = NavOptions.Builder()
                    .setPopUpTo(R.id.nav_graph, false) // 백스택 전체 비우기
                    .setLaunchSingleTop(true)
                    .build()
                navController.navigate(item.itemId, null, navOptions)
                true
            } else {
                false
            }
        }

        // 로그인/회원가입 화면에서는 하단 네비게이션 숨기기
        navController.addOnDestinationChangedListener { _, destination, _ ->
            when (destination.id) {
                R.id.loginFragment, R.id.registerFragment -> {
                    binding.bottomNav.visibility = View.GONE
                }
                else -> {
                    binding.bottomNav.visibility = View.VISIBLE
                }
            }
        }

        // 로그인 여부 확인 → 미로그인 시 로그인 화면으로
        if (FirebaseAuth.getInstance().currentUser == null) {
            navController.navigate(R.id.loginFragment)
        }
    }
}
