package com.example.artist.ui.feed

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.artist.databinding.FragmentFeedBinding
import com.example.artist.viewmodel.FeedViewModel
import com.google.android.material.chip.Chip
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class FeedFragment : Fragment() {

    private var _binding: FragmentFeedBinding? = null
    private val binding get() = _binding!!
    private val viewModel: FeedViewModel by viewModels()
    private lateinit var adapter: PerformanceAdapter

    companion object {
        const val PREF_NAME        = "artist_prefs"
        const val KEY_DEFAULT_REGION = "default_region"

        val REGIONS = listOf(
            "전체","서울","부산","대구","인천","광주","대전",
            "울산","세종","경기","강원","충북","충남",
            "전북","전남","경북","경남","제주"
        )
        val GENRES = listOf(
            "전체","음악","연극","뮤지컬","무용",
            "미술","사진","영화","기타"
        )
    }

    private var selectedRegion = "전체"
    private var selectedGenre  = "전체"
    private var feedJob: Job?  = null   // 이전 Flow 구독 취소용

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentFeedBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = PerformanceAdapter { performance ->
            val action = FeedFragmentDirections.actionFeedToConcertDetail(performance.performanceId)
            findNavController().navigate(action)
        }
        binding.rvFeed.layoutManager = LinearLayoutManager(requireContext())
        binding.rvFeed.adapter = adapter

        val prefs = requireContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        selectedRegion = prefs.getString(KEY_DEFAULT_REGION, "전체") ?: "전체"

        setupChips()
        setupTabs()
        setupSwipeRefresh()
        startFeedFlow()
    }

    private fun setupChips() {
        REGIONS.forEach { region ->
            binding.chipGroupRegion.addView(Chip(requireContext()).apply {
                text = region; isCheckable = true; isChecked = (region == selectedRegion)
            })
        }
        GENRES.forEach { genre ->
            binding.chipGroupGenre.addView(Chip(requireContext()).apply {
                text = genre; isCheckable = true; isChecked = (genre == selectedGenre)
            })
        }
        binding.chipGroupRegion.setOnCheckedStateChangeListener { group, ids ->
            if (ids.isNotEmpty()) {
                selectedRegion = group.findViewById<Chip>(ids[0])?.text?.toString() ?: "전체"
                startFeedFlow()
            }
        }
        binding.chipGroupGenre.setOnCheckedStateChangeListener { group, ids ->
            if (ids.isNotEmpty()) {
                selectedGenre = group.findViewById<Chip>(ids[0])?.text?.toString() ?: "전체"
                startFeedFlow()
            }
        }
    }

    private fun setupTabs() {
        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) { startFeedFlow() }
            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })
    }

    private fun setupSwipeRefresh() {
        // 실시간 리스너가 있어 pull-to-refresh는 시각적 피드백만 제공
        binding.swipeRefresh.setOnRefreshListener {
            binding.swipeRefresh.isRefreshing = false
            startFeedFlow()
        }
    }

    /** addSnapshotListener Flow를 구독 — 필터/탭 바뀔 때마다 재시작 */
    private fun startFeedFlow() {
        if (_binding == null || !isAdded) return
        binding.progressBar.visibility = View.VISIBLE

        // 이전 구독 취소
        feedJob?.cancel()

        val subscribedOnly = binding.tabLayout.selectedTabPosition == 1
        val flow = if (subscribedOnly)
            viewModel.getSubscribedPerformancesFlow(selectedRegion, selectedGenre)
        else
            viewModel.getPerformanceFeedFlow(selectedRegion, selectedGenre)

        feedJob = viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                flow.collect { list ->
                    if (_binding == null) return@collect
                    adapter.submitList(list)
                    binding.progressBar.visibility = View.GONE
                    binding.swipeRefresh.isRefreshing = false
                    binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        }
    }

    override fun onDestroyView() {
        feedJob?.cancel()
        super.onDestroyView()
        _binding = null
    }
}
