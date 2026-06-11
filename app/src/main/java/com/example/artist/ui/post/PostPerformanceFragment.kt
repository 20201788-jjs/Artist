package com.example.artist.ui.post

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.artist.databinding.FragmentPostPerformanceBinding
import com.example.artist.model.Performance
import com.example.artist.ui.feed.FeedFragment
import com.example.artist.viewmodel.PostViewModel
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.util.Calendar

class PostPerformanceFragment : Fragment() {

    private var _binding: FragmentPostPerformanceBinding? = null
    private val binding get() = _binding!!
    private val viewModel: PostViewModel by viewModels()

    private var selectedImageUri: Uri? = null
    private var selectedCalendar: Calendar = Calendar.getInstance()

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            selectedImageUri = it
            binding.ivPoster.setImageURI(it)
            binding.tvAddImage.visibility = View.GONE
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPostPerformanceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.ivPoster.setOnClickListener { pickImage.launch("image/*") }

        binding.spinnerRegion.adapter = ArrayAdapter(
            requireContext(), android.R.layout.simple_spinner_item, FeedFragment.REGIONS
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }

        binding.spinnerGenre.adapter = ArrayAdapter(
            requireContext(), android.R.layout.simple_spinner_item, FeedFragment.GENRES
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }

        binding.btnPickDate.setOnClickListener { showDateTimePicker() }
        binding.btnPost.setOnClickListener { postPerformance() }
    }

    private fun showDateTimePicker() {
        val now = Calendar.getInstance()
        DatePickerDialog(requireContext(), { _, year, month, day ->
            TimePickerDialog(requireContext(), { _, hour, minute ->
                selectedCalendar.set(year, month, day, hour, minute)
                binding.btnPickDate.text = "${month + 1}월 ${day}일 ${hour}시 ${minute}분"
            }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), false).show()
        }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun postPerformance() {
        val title       = binding.etTitle.text.toString().trim()
        val location    = binding.etLocation.text.toString().trim()
        val description = binding.etDescription.text.toString().trim()
        val price       = binding.etPrice.text.toString().trim().toIntOrNull() ?: 0
        val region      = binding.spinnerRegion.selectedItem?.toString() ?: "전체"
        val genre       = binding.spinnerGenre.selectedItem?.toString() ?: "전체"
        val lat         = binding.etLatitude.text.toString().trim().toDoubleOrNull() ?: 0.0
        val lng         = binding.etLongitude.text.toString().trim().toDoubleOrNull() ?: 0.0

        if (title.isEmpty() || location.isEmpty()) {
            Toast.makeText(requireContext(), "제목과 장소는 필수예요", Toast.LENGTH_SHORT).show()
            return
        }

        // 날짜를 선택하지 않은 경우 등록 시점의 현재 시각 + 1시간을 기본값으로 사용
        // (선택하지 않으면 앱 시작 시각이 기본값이라 과거 날짜가 되어 피드에 안 보이는 버그 방지)
        if (binding.btnPickDate.text.toString().startsWith("날짜와 시간 선택")) {
            selectedCalendar = Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1) }
        }

        binding.btnPost.isEnabled = false
        binding.progressBar.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            val currentUser = viewModel.getCurrentUser()
            if (currentUser == null) {
                Toast.makeText(requireContext(), "로그인이 필요해요", Toast.LENGTH_SHORT).show()
                binding.btnPost.isEnabled = true
                binding.progressBar.visibility = View.GONE
                return@launch
            }

            val performance = Performance(
                artistId        = currentUser.userId,
                artistName      = currentUser.name,
                title           = title,
                location        = location,
                description     = description,
                performanceDate = Timestamp(selectedCalendar.time),
                price           = price,
                region          = region,
                genre           = genre,
                latitude        = lat,
                longitude       = lng
            )

            val result = viewModel.createPerformance(performance, selectedImageUri)

            if (_binding == null) return@launch
            binding.btnPost.isEnabled = true
            binding.progressBar.visibility = View.GONE

            if (result.isSuccess) {
                Toast.makeText(requireContext(), "공연 공지가 올라갔습니다. 구독자들에게 알림이 갑니다", Toast.LENGTH_LONG).show()
                findNavController().popBackStack()
            } else {
                Toast.makeText(requireContext(), "등록 실패: ${result.exceptionOrNull()?.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
