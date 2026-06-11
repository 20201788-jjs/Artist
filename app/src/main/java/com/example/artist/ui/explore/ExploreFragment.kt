package com.example.artist.ui.explore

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
import com.example.artist.databinding.FragmentExploreBinding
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
import com.example.artist.R
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

class ExploreFragment : Fragment(), OnMapReadyCallback {

    private var _binding: FragmentExploreBinding? = null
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

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentExploreBinding.inflate(inflater, container, false)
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

    override fun onMapReady(map: GoogleMap) {
        googleMap = map

        // 위치 권한 확인
        val fineGranted = ContextCompat.checkSelfPermission(
            requireContext(), Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (fineGranted) {
            setupMap(true)
        } else {
            locationPermissionLauncher.launch(arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ))
        }

        // 마커 클릭 → 하단 카드 표시
        map.setOnMarkerClickListener { marker ->
            val performance = markerPerformanceMap[marker]
            if (performance != null) {
                selectedPerformance = performance
                showConcertCard(performance)
            }
            true
        }

        // 지도 빈 곳 클릭 → 카드 숨김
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
            // 현재 위치로 카메라 이동
            val fusedClient = LocationServices.getFusedLocationProviderClient(requireActivity())
            fusedClient.lastLocation.addOnSuccessListener { location ->
                if (location != null) {
                    val myPos = LatLng(location.latitude, location.longitude)
                    map.moveCamera(CameraUpdateFactory.newLatLngZoom(myPos, 12f))
                } else {
                    moveToCenterKorea()
                }
            }.addOnFailureListener { moveToCenterKorea() }
        } else {
            moveToCenterKorea()
        }

        loadPerformanceMarkers()
    }

    private fun moveToCenterKorea() {
        googleMap?.moveCamera(
            CameraUpdateFactory.newLatLngZoom(LatLng(36.5, 127.5), 7f)
        )
    }

    private fun loadPerformanceMarkers() {
        viewLifecycleOwner.lifecycleScope.launch {
            val performances = viewModel.getAllPerformancesWithLocation()
            val map = googleMap ?: return@launch

            markerPerformanceMap.clear()
            performances.forEach { perf ->
                val pos = LatLng(perf.latitude, perf.longitude)
                val marker = map.addMarker(
                    MarkerOptions()
                        .position(pos)
                        .title(perf.title)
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
