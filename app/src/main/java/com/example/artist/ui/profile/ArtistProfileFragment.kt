package com.example.artist.ui.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.example.artist.databinding.FragmentArtistProfileBinding
import com.example.artist.ui.feed.PerformanceAdapter
import com.example.artist.viewmodel.ArtistProfileViewModel
import kotlinx.coroutines.launch

class ArtistProfileFragment : Fragment() {

    private var _binding: FragmentArtistProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ArtistProfileViewModel by viewModels()
    private val args: ArtistProfileFragmentArgs by navArgs()
    private lateinit var performanceAdapter: PerformanceAdapter
    private var isSubscribed = false
    private var artistId: String = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentArtistProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        artistId = args.artistId

        performanceAdapter = PerformanceAdapter { }
        binding.rvPerformances.layoutManager = LinearLayoutManager(requireContext())
        binding.rvPerformances.adapter = performanceAdapter

        // 구독 버튼
        binding.btnSubscribe.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                if (_binding == null) return@launch
                binding.btnSubscribe.isEnabled = false

                if (isSubscribed) {
                    viewModel.unsubscribe(artistId)
                    isSubscribed = false
                    binding.btnSubscribe.text = "구독하기"
                    Toast.makeText(requireContext(), "구독을 취소했습니다", Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.subscribe(artistId)
                    isSubscribed = true
                    binding.btnSubscribe.text = "구독 중"
                    Toast.makeText(requireContext(), "구독했습니다", Toast.LENGTH_SHORT).show()
                }

                binding.btnSubscribe.isEnabled = true
            }
        }

        // 프로필 실시간 스트림 (followerCount 즉시 반영)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.getArtistFlow(artistId).collect { artist ->
                    if (_binding == null || artist == null) return@collect
                    binding.tvName.text      = artist.name
                    binding.tvGenre.text     = artist.genre.ifEmpty { "장르 미설정" }
                    binding.tvBio.text       = artist.bio
                    binding.tvFollowers.text = "구독자 ${artist.followerCount}명"

                    if (artist.profileImageUrl.isNotEmpty()) {
                        Glide.with(this@ArtistProfileFragment)
                            .load(artist.profileImageUrl)
                            .centerCrop()
                            .into(binding.ivProfile)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 화면에 돌아올 때마다 구독 상태 + 공연 목록 새로고침
        loadSubscribeStateAndPerformances()
    }

    private fun loadSubscribeStateAndPerformances() {
        viewLifecycleOwner.lifecycleScope.launch {
            // 구독 여부
            isSubscribed = viewModel.isSubscribed(artistId)
            if (_binding == null) return@launch
            binding.btnSubscribe.text = if (isSubscribed) "구독 중" else "구독하기"

            // 공연 목록 — whereEqualTo + orderBy 복합 쿼리는 Firestore 색인 필요
            // 색인 미생성 시 빈 리스트 반환될 수 있으므로 단순 쿼리로 가져온 후 클라이언트 정렬
            val performances = viewModel.getArtistPerformances(artistId)
            if (_binding == null) return@launch
            performanceAdapter.submitList(performances)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
