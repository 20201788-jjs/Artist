package com.example.artist.ui.feed

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.artist.databinding.ItemPerformanceBinding
import com.example.artist.model.Performance
import java.text.SimpleDateFormat
import java.util.Locale

class PerformanceAdapter(
    private val onItemClick: (Performance) -> Unit
) : ListAdapter<Performance, PerformanceAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemPerformanceBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(private val binding: ItemPerformanceBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(performance: Performance) {
            binding.tvArtistName.text = performance.artistName
            binding.tvTitle.text = performance.title
            binding.tvLocation.text = " ${performance.location}"

            // 가격 표시: 0원 = 무료, 양수 = n원
            binding.tvFree.text = if (performance.price == 0) "무료" else "${performance.price}원"

            val sdf = SimpleDateFormat("MM월 dd일 HH:mm", Locale.KOREA)
            binding.tvDate.text = sdf.format(performance.performanceDate.toDate())

            // 예술가 프로필 이미지 (사각형)
            if (performance.artistImageUrl.isNotEmpty()) {
                Glide.with(binding.root)
                    .load(performance.artistImageUrl)
                    .centerCrop()
                    .into(binding.ivArtistProfile)
            }

            // 공연 포스터 이미지
            if (performance.imageUrl.isNotEmpty()) {
                Glide.with(binding.root)
                    .load(performance.imageUrl)
                    .centerCrop()
                    .into(binding.ivPerformanceImage)
            }

            binding.root.setOnClickListener { onItemClick(performance) }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<Performance>() {
        override fun areItemsTheSame(oldItem: Performance, newItem: Performance) =
            oldItem.performanceId == newItem.performanceId

        override fun areContentsTheSame(oldItem: Performance, newItem: Performance) =
            oldItem == newItem
    }
}
