package com.example.artist.ui.explore

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.artist.databinding.ItemArtistBinding
import com.example.artist.model.Artist

class ArtistAdapter(
    private val onItemClick: (Artist) -> Unit
) : RecyclerView.Adapter<ArtistAdapter.ViewHolder>() {

    private var originalList: List<Artist> = emptyList()
    private var displayList: List<Artist> = emptyList()

    fun setOriginalList(list: List<Artist>) {
        originalList = list
        displayList = list
        notifyDataSetChanged()
    }

    // 이름 또는 장르로 필터링
    fun filter(query: String) {
        displayList = if (query.isEmpty()) {
            originalList
        } else {
            originalList.filter {
                it.name.contains(query, ignoreCase = true) ||
                it.genre.contains(query, ignoreCase = true)
            }
        }
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemArtistBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(displayList[position])
    }

    override fun getItemCount() = displayList.size

    inner class ViewHolder(private val binding: ItemArtistBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(artist: Artist) {
            binding.tvName.text = artist.name
            binding.tvGenre.text = artist.genre.ifEmpty { "장르 미설정" }
            binding.tvFollowers.text = "구독자 ${artist.followerCount}명"

            if (artist.profileImageUrl.isNotEmpty()) {
                Glide.with(binding.root)
                    .load(artist.profileImageUrl)
                    .centerCrop()
                    .into(binding.ivProfile)
            }

            binding.root.setOnClickListener { onItemClick(artist) }
        }
    }
}
