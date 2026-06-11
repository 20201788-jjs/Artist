package com.example.artist.ui.concert

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.navArgs
import com.bumptech.glide.Glide
import com.example.artist.R
import com.example.artist.databinding.FragmentConcertDetailBinding
import com.example.artist.viewmodel.ConcertDetailViewModel
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

class ConcertDetailFragment : Fragment(), OnMapReadyCallback {

    private var _binding: FragmentConcertDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ConcertDetailViewModel by viewModels()
    private val args: ConcertDetailFragmentArgs by navArgs()

    private var googleMap: GoogleMap? = null
    private var performanceLat = 0.0
    private var performanceLng = 0.0
    // 데이터 로드 완료 여부 — 지도/데이터 중 늦게 오는 쪽이 마커를 찍음
    private var dataLoaded = false
    private var mapReady   = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentConcertDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // tvNoLocation은 기본 GONE — 좌표가 실제로 없을 때만 표시
        binding.tvNoLocation.visibility = View.GONE

        val mapFrag = childFragmentManager.findFragmentById(R.id.map_fragment) as SupportMapFragment
        mapFrag.getMapAsync(this)

        loadPerformance()
    }

    private fun loadPerformance() {
        viewLifecycleOwner.lifecycleScope.launch {
            val performance = viewModel.getPerformance(args.performanceId) ?: return@launch
            if (_binding == null) return@launch

            val sdf = SimpleDateFormat("MM월 dd일 (E) HH:mm", Locale.KOREAN)

            binding.tvTitle.text       = performance.title
            binding.tvArtistName.text  = performance.artistName
            binding.tvDate.text        = sdf.format(performance.performanceDate.toDate())
            binding.tvLocation.text    = performance.location
            binding.tvPrice.text       = if (performance.price == 0) "무료" else "${performance.price}원"
            binding.tvDescription.text = performance.description

            if (performance.imageUrl.isNotEmpty()) {
                Glide.with(this@ConcertDetailFragment)
                    .load(performance.imageUrl).centerCrop().into(binding.ivPoster)
            }

            performanceLat = performance.latitude
            performanceLng = performance.longitude
            dataLoaded = true

            // 지도가 이미 준비됐으면 바로 마커 찍기, 아니면 onMapReady에서 처리
            if (mapReady) placeMarkerOrShowError()

            // 찜하기 버튼
            val uid = viewModel.currentUserId
            if (uid != null) {
                val liked = viewModel.isLiked(uid, performance.performanceId)
                updateLikeButton(liked)
                binding.btnLike.setOnClickListener {
                    viewLifecycleOwner.lifecycleScope.launch {
                        val nowLiked = viewModel.isLiked(uid, performance.performanceId)
                        if (nowLiked) {
                            viewModel.unlike(uid, performance.performanceId)
                            updateLikeButton(false)
                            Toast.makeText(requireContext(), "찜을 취소했습니다", Toast.LENGTH_SHORT).show()
                        } else {
                            viewModel.like(uid, performance.performanceId)
                            updateLikeButton(true)
                            Toast.makeText(requireContext(), "찜했습니다", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            } else {
                binding.btnLike.setOnClickListener {
                    Toast.makeText(requireContext(), "로그인이 필요합니다", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun updateLikeButton(liked: Boolean) {
        binding.btnLike.text = if (liked) "찜 취소" else "찜하기"
    }

    /**
     * 데이터와 지도 모두 준비된 후 호출
     * 좌표가 있으면 마커 표시, 없으면 안내 텍스트 표시
     */
    private fun placeMarkerOrShowError() {
        if (_binding == null) return
        if (performanceLat == 0.0 && performanceLng == 0.0) {
            // 실제로 좌표가 없는 경우에만 안내 표시
            binding.tvNoLocation.visibility = View.VISIBLE
            return
        }
        binding.tvNoLocation.visibility = View.GONE
        googleMap?.let { map ->
            val pos = LatLng(performanceLat, performanceLng)
            map.addMarker(
                MarkerOptions()
                    .position(pos)
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
            )
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(pos, 15f))
        }
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        mapReady = true
        // 데이터가 이미 로드됐으면 바로 마커 찍기
        if (dataLoaded) placeMarkerOrShowError()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
