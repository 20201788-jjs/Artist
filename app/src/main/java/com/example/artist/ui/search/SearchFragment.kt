package com.example.artist.ui.search

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.artist.databinding.FragmentSearchBinding
import com.example.artist.ui.explore.ArtistAdapter
import com.example.artist.viewmodel.ExploreViewModel
import kotlinx.coroutines.launch

class SearchFragment : Fragment() {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ExploreViewModel by viewModels()
    private lateinit var adapter: ArtistAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = ArtistAdapter { artist ->
            val action = SearchFragmentDirections.actionSearchToArtistProfile(artist.artistId)
            findNavController().navigate(action)
        }
        binding.rvArtists.layoutManager = LinearLayoutManager(requireContext())
        binding.rvArtists.adapter = adapter

        // 실시간 아티스트 목록
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.artistList.collect { artists ->
                    if (_binding == null) return@collect
                    binding.progressBar.visibility = View.GONE
                    adapter.setOriginalList(artists)
                    binding.tvEmpty.visibility = if (artists.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        }

        binding.progressBar.visibility = View.VISIBLE

        // 검색창
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean { adapter.filter(query ?: ""); return true }
            override fun onQueryTextChange(newText: String?): Boolean { adapter.filter(newText ?: ""); return true }
        })
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
