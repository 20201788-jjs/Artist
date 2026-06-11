package com.example.artist.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.artist.R
import com.example.artist.databinding.FragmentRegisterBinding
import com.example.artist.model.UserType
import com.example.artist.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

class RegisterFragment : Fragment() {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AuthViewModel by viewModels()

    // 중복 제출 방지 플래그
    private var isLoading = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnRegister.setOnClickListener {
            // 이미 요청 중이면 무시 → Double Submit 방지
            if (isLoading) return@setOnClickListener

            // 레이아웃 id: et_name → etName, et_email → etEmail 등 ViewBinding camelCase 변환
            val email    = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString()
            val name     = binding.etName.text.toString().trim()
            // rb_artist → rbArtist
            val userType = if (binding.rbArtist.isChecked) UserType.ARTIST else UserType.FAN

            // 입력값 검증
            if (email.isEmpty() || password.isEmpty() || name.isEmpty()) {
                Toast.makeText(requireContext(), "모든 항목을 입력해주세요", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (password.length < 6) {
                Toast.makeText(requireContext(), "비밀번호는 6자 이상이어야 해요", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // 로딩 상태 진입
            setLoadingState(true)

            viewLifecycleOwner.lifecycleScope.launch {
                val result = viewModel.signUp(email, password, name, userType)

                // 코루틴 재개 시점에 View가 살아있는지 확인
                if (_binding == null || !isAdded) return@launch

                if (result.isSuccess) {
                    // 성공 시엔 로딩 복원 없이 바로 화면 전환
                    Toast.makeText(requireContext(), "환영해요! 🎉", Toast.LENGTH_SHORT).show()
                    findNavController().navigate(R.id.action_register_to_feed)
                } else {
                    // 실패 시에만 로딩 해제하고 에러 표시
                    setLoadingState(false)
                    val msg = result.exceptionOrNull()?.message ?: "알 수 없는 오류"
                    Toast.makeText(requireContext(), "가입 실패: $msg", Toast.LENGTH_LONG).show()
                }
            }
        }

        binding.tvGoLogin.setOnClickListener {
            findNavController().popBackStack()
        }
    }

    /**
     * loading=true  → 버튼/입력 비활성화 + 스피너 표시
     * loading=false → 버튼/입력 복원   + 스피너 숨김
     */
    private fun setLoadingState(loading: Boolean) {
        isLoading = loading
        _binding?.let { b ->
            b.btnRegister.isEnabled  = !loading
            // progress_bar → progressBar (ViewBinding camelCase)
            b.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
            b.etEmail.isEnabled      = !loading
            b.etPassword.isEnabled   = !loading
            b.etName.isEnabled       = !loading
            // rb_artist → rbArtist, rb_fan → rbFan
            b.rbArtist.isEnabled     = !loading
            b.rbFan.isEnabled        = !loading
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
