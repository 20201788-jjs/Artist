package com.example.artist.ui.mypage

import android.app.AlertDialog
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.bumptech.glide.Glide
import com.example.artist.R
import com.example.artist.databinding.FragmentMyPageBinding
import com.example.artist.model.UserType
import com.example.artist.viewmodel.MyPageViewModel
import kotlinx.coroutines.launch

class MyPageFragment : Fragment() {

    private var _binding: FragmentMyPageBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MyPageViewModel by viewModels()

    private var currentUserId: String? = null
    private var currentUserType: UserType = UserType.FAN
    private var currentProfileImageUrl: String = ""

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { uploadProfileImage(it) }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMyPageBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        loadUserInfo()
        setupButtons()
    }

    private fun loadUserInfo() {
        viewLifecycleOwner.lifecycleScope.launch {
            val user = viewModel.getCurrentUser() ?: return@launch
            if (_binding == null) return@launch

            currentUserId           = user.userId
            currentUserType         = user.userType
            currentProfileImageUrl  = user.profileImageUrl

            binding.tvName.text  = user.name
            binding.tvEmail.text = user.email

            if (user.profileImageUrl.isNotEmpty()) {
                Glide.with(this@MyPageFragment).load(user.profileImageUrl).centerCrop().into(binding.ivProfile)
            }

            if (user.userType == UserType.ARTIST) {
                // 아티스트: 구독자 수 실시간 + 아티스트 전용 버튼 표시
                binding.layoutFollower.visibility     = View.VISIBLE
                binding.tvArtistBadge.visibility      = View.VISIBLE
                binding.btnPostPerformance.visibility = View.VISIBLE
                binding.btnMyConcerts.visibility      = View.VISIBLE
                binding.layoutLikedConcerts.visibility = View.VISIBLE  // 아티스트도 찜한 공연 표시

                viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    viewModel.getArtistFlow(user.userId).collect { artist ->
                        if (_binding == null) return@collect
                        binding.tvFollowerCount.text = "구독자 ${artist?.followerCount ?: 0}명"
                    }
                }
            } else {
                // 팬: 아티스트 버튼 숨기고 찜한 공연 버튼 표시
                binding.btnPostPerformance.visibility  = View.GONE
                binding.btnMyConcerts.visibility       = View.GONE
                binding.layoutLikedConcerts.visibility = View.VISIBLE
            }
        }
    }

    private fun setupButtons() {
        binding.ivProfile.setOnClickListener { pickImage.launch("image/*") }

        // 기본 지역 Spinner
        val prefs = requireContext().getSharedPreferences(
            com.example.artist.ui.feed.FeedFragment.PREF_NAME, android.content.Context.MODE_PRIVATE
        )
        val regionAdapter = android.widget.ArrayAdapter(
            requireContext(), android.R.layout.simple_spinner_item,
            com.example.artist.ui.feed.FeedFragment.REGIONS
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        binding.spinnerDefaultRegion.adapter = regionAdapter

        val savedRegion = prefs.getString(com.example.artist.ui.feed.FeedFragment.KEY_DEFAULT_REGION, "전체") ?: "전체"
        binding.spinnerDefaultRegion.setSelection(
            com.example.artist.ui.feed.FeedFragment.REGIONS.indexOf(savedRegion).coerceAtLeast(0)
        )
        binding.spinnerDefaultRegion.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                prefs.edit().putString(
                    com.example.artist.ui.feed.FeedFragment.KEY_DEFAULT_REGION,
                    com.example.artist.ui.feed.FeedFragment.REGIONS[position]
                ).apply()
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }

        binding.btnEditProfile.setOnClickListener { showEditProfileDialog() }
        binding.btnPostPerformance.setOnClickListener { findNavController().navigate(R.id.action_mypage_to_post) }
        binding.btnMyConcerts.setOnClickListener { findNavController().navigate(R.id.action_mypage_to_my_concerts) }
        binding.btnLikedConcerts.setOnClickListener { findNavController().navigate(R.id.action_mypage_to_liked_concerts) }
        binding.btnLogout.setOnClickListener {
            viewModel.signOut()
            findNavController().navigate(R.id.action_mypage_to_login)
        }
        binding.btnDeleteAccount.setOnClickListener { showDeleteAccountDialog() }
    }

    private fun uploadProfileImage(uri: Uri) {
        viewLifecycleOwner.lifecycleScope.launch {
            Toast.makeText(requireContext(), "이미지 업로드 중...", Toast.LENGTH_SHORT).show()
            val result = viewModel.uploadProfileImage(uri)
            if (_binding == null) return@launch
            if (result.isSuccess) {
                val url = result.getOrNull()!!
                currentProfileImageUrl = url
                Glide.with(this@MyPageFragment).load(url).centerCrop().into(binding.ivProfile)
                Toast.makeText(requireContext(), "프로필 이미지가 변경됐습니다", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(requireContext(), "업로드 실패: ${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showEditProfileDialog() {
        val context = requireContext()
        val container = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 16, 48, 0) }

        val tvHint = android.widget.TextView(context).apply {
            text = "* 프로필 사진은 상단 이미지를 직접 눌러 변경하세요"
            textSize = 12f; setTextColor(android.graphics.Color.parseColor("#757575")); setPadding(0, 0, 0, 16)
        }
        val etNameLayout = com.google.android.material.textfield.TextInputLayout(context, null, com.google.android.material.R.attr.textInputOutlinedStyle).apply { hint = "닉네임" }
        val etNameEdit   = com.google.android.material.textfield.TextInputEditText(context).apply { setText(binding.tvName.text) }
        etNameLayout.addView(etNameEdit)
        container.addView(tvHint); container.addView(etNameLayout)

        var etBioEdit:   com.google.android.material.textfield.TextInputEditText? = null
        var etGenreEdit: com.google.android.material.textfield.TextInputEditText? = null

        if (currentUserType == UserType.ARTIST) {
            val bioLayout = com.google.android.material.textfield.TextInputLayout(context, null, com.google.android.material.R.attr.textInputOutlinedStyle).apply { hint = "한 줄 소개"; setPadding(0, 8, 0, 0) }
            etBioEdit = com.google.android.material.textfield.TextInputEditText(context)
            bioLayout.addView(etBioEdit); container.addView(bioLayout)

            val genreLayout = com.google.android.material.textfield.TextInputLayout(context, null, com.google.android.material.R.attr.textInputOutlinedStyle).apply { hint = "장르"; setPadding(0, 8, 0, 0) }
            etGenreEdit = com.google.android.material.textfield.TextInputEditText(context)
            genreLayout.addView(etGenreEdit); container.addView(genreLayout)
        }

        AlertDialog.Builder(context).setTitle("프로필 수정").setView(container)
            .setPositiveButton("저장") { _, _ ->
                val name  = etNameEdit.text.toString().trim()
                val bio   = etBioEdit?.text.toString().trim() ?: ""
                val genre = etGenreEdit?.text.toString().trim() ?: ""
                if (name.isEmpty()) { Toast.makeText(context, "닉네임을 입력해주세요", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                viewLifecycleOwner.lifecycleScope.launch {
                    val result = viewModel.updateUserProfile(name, bio, genre)
                    if (_binding == null) return@launch
                    if (result.isSuccess) { binding.tvName.text = name; Toast.makeText(requireContext(), "프로필이 수정됐습니다", Toast.LENGTH_SHORT).show() }
                    else Toast.makeText(requireContext(), "수정 실패: ${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                }
            }.setNegativeButton("취소", null).show()
    }

    private fun showDeleteAccountDialog() {
        AlertDialog.Builder(requireContext()).setTitle("회원 탈퇴")
            .setMessage("정말 탈퇴하시겠습니까?\n탈퇴 시 모든 데이터가 삭제되며 복구할 수 없습니다.")
            .setPositiveButton("탈퇴") { _, _ -> showReauthDialog() }
            .setNegativeButton("취소", null).show()
    }

    private fun showReauthDialog() {
        val context = requireContext()
        val inputLayout = com.google.android.material.textfield.TextInputLayout(context, null, com.google.android.material.R.attr.textInputOutlinedStyle).apply { hint = "현재 비밀번호"; setPadding(48, 16, 48, 0) }
        val etPassword  = com.google.android.material.textfield.TextInputEditText(context).apply { inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD }
        inputLayout.addView(etPassword)
        val container = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; addView(inputLayout) }

        AlertDialog.Builder(context).setTitle("본인 확인").setMessage("보안을 위해 현재 비밀번호를 입력해주세요.").setView(container)
            .setPositiveButton("확인") { _, _ ->
                val pw = etPassword.text.toString()
                if (pw.isEmpty()) { Toast.makeText(context, "비밀번호를 입력해주세요", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                proceedDeleteAccount(pw)
            }.setNegativeButton("취소", null).show()
    }

    private fun proceedDeleteAccount(password: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            val reauthResult = viewModel.reauthenticate(password)
            if (_binding == null) return@launch
            if (reauthResult.isFailure) { Toast.makeText(requireContext(), "비밀번호가 올바르지 않습니다", Toast.LENGTH_LONG).show(); return@launch }

            val deleteResult = viewModel.deleteAccount()
            if (_binding == null) return@launch
            if (deleteResult.isSuccess) {
                Toast.makeText(requireContext(), "계정이 삭제됐습니다", Toast.LENGTH_SHORT).show()
                findNavController().navigate(R.id.action_mypage_to_login)
            } else {
                Toast.makeText(requireContext(), "탈퇴 실패: ${deleteResult.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
