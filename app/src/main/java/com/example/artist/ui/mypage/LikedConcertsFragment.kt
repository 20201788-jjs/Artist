package com.example.artist.ui.mypage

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
import com.example.artist.R
import com.example.artist.databinding.FragmentLikedConcertsBinding
import com.example.artist.ui.feed.PerformanceAdapter
import com.example.artist.viewmodel.MyPageViewModel
import kotlinx.coroutines.launch

class LikedConcertsFragment : Fragment() {

    private var _binding: FragmentLikedConcertsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MyPageViewModel by viewModels()
    private lateinit var adapter: PerformanceAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLikedConcertsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = PerformanceAdapter { performance ->
            findNavController().navigate(
                R.id.action_liked_concerts_to_concert_detail,
                android.os.Bundle().apply {
                    putString("performanceId", performance.performanceId)
                }
            )
        }
        binding.rvLikedConcerts.layoutManager = LinearLayoutManager(requireContext())
        binding.rvLikedConcerts.adapter = adapter

        loadLikedConcerts()
    }

    private fun loadLikedConcerts() {
        viewLifecycleOwner.lifecycleScope.launch {
            val user = viewModel.getCurrentUser() ?: return@launch
            if (_binding == null) return@launch

            binding.progressBar.visibility = View.VISIBLE

            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.getLikedPerformanceIdsFlow(user.userId).collect { stubs ->
                    if (_binding == null) return@collect
                    binding.progressBar.visibility = View.GONE

                    if (stubs.isEmpty()) {
                        binding.tvEmpty.visibility = View.VISIBLE
                        binding.rvLikedConcerts.visibility = View.GONE
                        return@collect
                    }

                    val performances = stubs.mapNotNull {
                        viewModel.getPerformance(it.performanceId)
                    }
                    binding.tvEmpty.visibility = if (performances.isEmpty()) View.VISIBLE else View.GONE
                    binding.rvLikedConcerts.visibility = if (performances.isEmpty()) View.GONE else View.VISIBLE
                    adapter.submitList(performances)
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
