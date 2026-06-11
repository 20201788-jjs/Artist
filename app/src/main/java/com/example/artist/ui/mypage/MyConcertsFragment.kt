package com.example.artist.ui.mypage

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.artist.databinding.FragmentMyConcertsBinding
import com.example.artist.databinding.ItemMyConcertBinding
import com.example.artist.model.Performance
import com.example.artist.viewmodel.MyConcertsViewModel
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MyConcertsFragment : Fragment() {

    private var _binding: FragmentMyConcertsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MyConcertsViewModel by viewModels()
    private lateinit var adapter: MyConcertAdapter

    // 수정 중인 공연 이미지 URI (갤러리 선택용)
    private var editImageUri: Uri? = null
    private var editSelectedCalendar: Calendar = Calendar.getInstance()
    private var onImagePickedCallback: ((Uri) -> Unit)? = null

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { onImagePickedCallback?.invoke(it) }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMyConcertsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = MyConcertAdapter(
            onEditClick   = { performance -> showEditScreen(performance) },
            onDeleteClick = { performance -> showDeleteDialog(performance) }
        )
        binding.rvMyConcerts.layoutManager = LinearLayoutManager(requireContext())
        binding.rvMyConcerts.adapter = adapter

        loadMyConcerts()
    }

    override fun onResume() {
        super.onResume()
        loadMyConcerts()
    }

    private fun loadMyConcerts() {
        if (_binding == null) return
        binding.progressBar.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            val list = viewModel.getMyPerformances()
            if (_binding == null) return@launch

            binding.progressBar.visibility = View.GONE
            adapter.submitList(list)
            binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    // ──────────────────────────────────────
    // 수정 화면 — DatePickerDialog 연동 포함
    // ──────────────────────────────────────
    private fun showEditScreen(performance: Performance) {
        val context = requireContext()

        // 초기 날짜를 기존 공연 날짜로 설정
        editSelectedCalendar = Calendar.getInstance().apply {
            time = performance.performanceDate.toDate()
        }
        editImageUri = null

        // 날짜 표시용 포맷
        val sdf = SimpleDateFormat("MM월 dd일 HH:mm", Locale.KOREA)

        // ── 입력 필드 구성 ──
        val scrollView = android.widget.ScrollView(context)
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 16, 48, 16)
        }
        scrollView.addView(container)

        fun makeInput(hint: String, defaultText: String = "") =
            com.google.android.material.textfield.TextInputLayout(
                context, null,
                com.google.android.material.R.attr.textInputOutlinedStyle
            ).apply {
                this.hint = hint
                setPadding(0, 8, 0, 0)
                addView(com.google.android.material.textfield.TextInputEditText(context).apply {
                    setText(defaultText)
                })
            }

        val titleLayout    = makeInput("공연 제목", performance.title)
        val locationLayout = makeInput("공연 장소", performance.location)
        val descLayout     = makeInput("공연 소개", performance.description)
        val latLayout      = makeInput("위도 (latitude)", performance.latitude.toString())
        val lngLayout      = makeInput("경도 (longitude)", performance.longitude.toString())

        // ── 날짜/시간 선택 버튼 ──
        val btnPickDate = com.google.android.material.button.MaterialButton(
            context, null,
            com.google.android.material.R.attr.borderlessButtonStyle
        ).apply {
            text = "날짜: ${sdf.format(editSelectedCalendar.time)}"
            setTextColor(android.graphics.Color.parseColor("#1565C0"))
            setPadding(0, 16, 0, 0)
        }
        btnPickDate.setOnClickListener {
            val c = editSelectedCalendar
            DatePickerDialog(context, { _, year, month, day ->
                TimePickerDialog(context, { _, hour, minute ->
                    editSelectedCalendar.set(year, month, day, hour, minute)
                    btnPickDate.text = "날짜: ${sdf.format(editSelectedCalendar.time)}"
                }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show()
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
        }

        // ── 포스터 이미지 선택 ──
        val ivPreview = android.widget.ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 240
            ).apply { topMargin = 16 }
            scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(android.graphics.Color.parseColor("#BDBDBD"))
        }
        // 기존 포스터 이미지 미리보기
        if (performance.imageUrl.isNotEmpty()) {
            Glide.with(this).load(performance.imageUrl).centerCrop().into(ivPreview)
        }

        val btnPickImage = com.google.android.material.button.MaterialButton(
            context, null,
            com.google.android.material.R.attr.borderlessButtonStyle
        ).apply {
            text = "포스터 이미지 변경 (선택)"
            setTextColor(android.graphics.Color.parseColor("#1565C0"))
            setPadding(0, 8, 0, 8)
        }
        onImagePickedCallback = { uri ->
            editImageUri = uri
            ivPreview.setImageURI(uri)
            btnPickImage.text = "이미지 선택됨"
        }
        btnPickImage.setOnClickListener {
            pickImage.launch("image/*")
        }

        // ── 무료 스위치 ──
        // ── 가격 입력 ──
        val priceLayout = makeInput("가격 (원) — 0원 입력 시 무료", performance.price.toString())

        // ── 지역/장르 Spinner ──
        val regionLabel = android.widget.TextView(context).apply { text = "지역 선택"; textSize = 13f; setPadding(0, 16, 0, 4) }
        val spinnerRegion = android.widget.Spinner(context)
        val regionAdapter = android.widget.ArrayAdapter(context, android.R.layout.simple_spinner_item, com.example.artist.ui.feed.FeedFragment.REGIONS)
            .apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        spinnerRegion.adapter = regionAdapter
        spinnerRegion.setSelection(com.example.artist.ui.feed.FeedFragment.REGIONS.indexOf(performance.region).coerceAtLeast(0))

        val genreLabel = android.widget.TextView(context).apply { text = "장르 선택"; textSize = 13f; setPadding(0, 16, 0, 4) }
        val spinnerGenre = android.widget.Spinner(context)
        val genreAdapter = android.widget.ArrayAdapter(context, android.R.layout.simple_spinner_item, com.example.artist.ui.feed.FeedFragment.GENRES)
            .apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        spinnerGenre.adapter = genreAdapter
        spinnerGenre.setSelection(com.example.artist.ui.feed.FeedFragment.GENRES.indexOf(performance.genre).coerceAtLeast(0))

        container.addView(titleLayout)
        container.addView(locationLayout)
        container.addView(descLayout)
        container.addView(latLayout)
        container.addView(lngLayout)
        container.addView(btnPickDate)
        container.addView(ivPreview)
        container.addView(btnPickImage)
        container.addView(priceLayout)
        container.addView(regionLabel)
        container.addView(spinnerRegion)
        container.addView(genreLabel)
        container.addView(spinnerGenre)

        AlertDialog.Builder(context)
            .setTitle("공연 수정")
            .setView(scrollView)
            .setPositiveButton("저장") { _, _ ->
                val newTitle    = (titleLayout.editText?.text ?: "").toString().trim()
                val newLocation = (locationLayout.editText?.text ?: "").toString().trim()
                val newDesc     = (descLayout.editText?.text ?: "").toString().trim()
                val newLat      = (latLayout.editText?.text ?: "").toString().trim().toDoubleOrNull() ?: 0.0
                val newLng      = (lngLayout.editText?.text ?: "").toString().trim().toDoubleOrNull() ?: 0.0
                val newPrice    = (priceLayout.editText?.text ?: "").toString().trim().toIntOrNull() ?: 0
                val newRegion   = spinnerRegion.selectedItem?.toString() ?: "전체"
                val newGenre    = spinnerGenre.selectedItem?.toString() ?: "전체"
                val newDate     = Timestamp(editSelectedCalendar.time)

                if (newTitle.isEmpty() || newLocation.isEmpty()) {
                    Toast.makeText(context, "제목과 장소는 필수입니다", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                viewLifecycleOwner.lifecycleScope.launch {
                    Toast.makeText(context, "저장 중...", Toast.LENGTH_SHORT).show()
                    val result = viewModel.updatePerformance(
                        performanceId   = performance.performanceId,
                        title           = newTitle,
                        location        = newLocation,
                        description     = newDesc,
                        price           = newPrice,
                        performanceDate = newDate,
                        imageUri        = editImageUri,
                        latitude        = newLat,
                        longitude       = newLng,
                        region          = newRegion,
                        genre           = newGenre
                    )
                    if (_binding == null) return@launch

                    if (result.isSuccess) {
                        Toast.makeText(requireContext(), "공연 정보가 수정됐습니다", Toast.LENGTH_SHORT).show()
                        loadMyConcerts()
                    } else {
                        Toast.makeText(
                            requireContext(),
                            "수정 실패: ${result.exceptionOrNull()?.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun showDeleteDialog(performance: Performance) {
        AlertDialog.Builder(requireContext())
            .setTitle("공연 삭제")
            .setMessage("'${performance.title}' 공연을 삭제하시겠습니까?\n삭제 후 복구할 수 없습니다.")
            .setPositiveButton("삭제") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    val result = viewModel.deletePerformance(performance.performanceId)
                    if (_binding == null) return@launch

                    if (result.isSuccess) {
                        Toast.makeText(requireContext(), "공연이 삭제됐습니다", Toast.LENGTH_SHORT).show()
                        loadMyConcerts()
                    } else {
                        Toast.makeText(
                            requireContext(),
                            "삭제 실패: ${result.exceptionOrNull()?.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

// ──────────────────────────────────────
// 내 공연 어댑터
// ──────────────────────────────────────
class MyConcertAdapter(
    private val onEditClick:   (Performance) -> Unit,
    private val onDeleteClick: (Performance) -> Unit
) : RecyclerView.Adapter<MyConcertAdapter.ViewHolder>() {

    private var list: List<Performance> = emptyList()

    fun submitList(newList: List<Performance>) {
        list = newList
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemMyConcertBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(list[position])
    }

    override fun getItemCount() = list.size

    inner class ViewHolder(private val binding: ItemMyConcertBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(performance: Performance) {
            binding.tvTitle.text    = performance.title
            binding.tvLocation.text = performance.location
            binding.tvFree.text     = if (performance.price == 0) "무료" else "${performance.price}원"

            val sdf = SimpleDateFormat("MM월 dd일 HH:mm", Locale.KOREA)
            binding.tvDate.text = sdf.format(performance.performanceDate.toDate())

            binding.btnEdit.setOnClickListener   { onEditClick(performance) }
            binding.btnDelete.setOnClickListener { onDeleteClick(performance) }
        }
    }
}
