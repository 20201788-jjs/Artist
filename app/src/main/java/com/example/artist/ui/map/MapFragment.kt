package com.example.artist.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.artist.R
import com.example.artist.databinding.FragmentMapBinding
import com.example.artist.model.Performance
import com.example.artist.viewmodel.ExploreViewModel
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

class MapFragment : Fragment(), OnMapReadyCallback {

    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ExploreViewModel by viewModels()

    private var googleMap: GoogleMap? = null
    private val markerPerformanceMap = mutableMapOf<Marker, Performance>()
    private var selectedPerformance: Performance? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                      permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        setupMap(granted)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val mapFrag = childFragmentManager.findFragmentById(R.id.map_fragment) as SupportMapFragment
        mapFrag.getMapAsync(this)

        binding.cardConcertInfo.setOnClickListener {
            selectedPerformance?.let { perf ->
                findNavController().navigate(
                    R.id.concertDetailFragment,
                    android.os.Bundle().apply { putString("performanceId", perf.performanceId) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 지도가 이미 준비됐으면 탭 재진입 시 마커 새로고침
        if (googleMap != null) loadPerformanceMarkers()
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map

        val fineGranted = ContextCompat.checkSelfPermission(
            requireContext(), Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (fineGranted) setupMap(true)
        else locationPermissionLauncher.launch(arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ))

        // 마커 클릭 → InfoWindow 표시 + 하단 카드 표시
        map.setOnMarkerClickListener { marker ->
            markerPerformanceMap[marker]?.let { perf ->
                selectedPerformance = perf
                showConcertCard(perf)
                marker.showInfoWindow()   // 공연 제목 InfoWindow
            }
            true
        }

        // InfoWindow 클릭 → 공연 상세 이동
        map.setOnInfoWindowClickListener { marker ->
            markerPerformanceMap[marker]?.let { perf ->
                findNavController().navigate(
                    R.id.concertDetailFragment,
                    android.os.Bundle().apply { putString("performanceId", perf.performanceId) }
                )
            }
        }

        map.setOnMapClickListener {
            binding.cardConcertInfo.visibility = View.GONE
            selectedPerformance = null
        }
    }

    @SuppressLint("MissingPermission")
    private fun setupMap(locationGranted: Boolean) {
        val map = googleMap ?: return
        if (locationGranted) {
            map.isMyLocationEnabled = true
            LocationServices.getFusedLocationProviderClient(requireActivity()).lastLocation
                .addOnSuccessListener { loc ->
                    if (loc != null) map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(loc.latitude, loc.longitude), 12f))
                    else moveToCenterKorea()
                }.addOnFailureListener { moveToCenterKorea() }
        } else moveToCenterKorea()

        loadPerformanceMarkers()
    }

    private fun moveToCenterKorea() {
        googleMap?.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(36.5, 127.5), 7f))
    }

    private fun loadPerformanceMarkers() {
        viewLifecycleOwner.lifecycleScope.launch {
            val performances = viewModel.getAllPerformancesWithLocation()
            val map = googleMap ?: return@launch
            markerPerformanceMap.clear()
            map.clear()

            performances.forEach { perf ->
                val marker = map.addMarker(
                    MarkerOptions()
                        .position(LatLng(perf.latitude, perf.longitude))
                        .title(perf.title)          // InfoWindow에 표시될 공연 제목
                        .snippet(perf.artistName)   // InfoWindow 서브텍스트
                        .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
                )
                if (marker != null) markerPerformanceMap[marker] = perf
            }
        }
    }

    private fun showConcertCard(performance: Performance) {
        val sdf = SimpleDateFormat("MM월 dd일 HH:mm", Locale.KOREAN)
        binding.tvCardTitle.text  = performance.title
        binding.tvCardArtist.text = performance.artistName
        binding.tvCardDate.text   = sdf.format(performance.performanceDate.toDate())
        binding.cardConcertInfo.visibility = View.VISIBLE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
