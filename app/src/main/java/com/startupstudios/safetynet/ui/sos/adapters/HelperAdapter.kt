package com.startupstudios.safetynet.ui.sos.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import coil.transform.CircleCropTransformation
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.data.remote.dto.response.HelperData
import com.startupstudios.safetynet.databinding.ItemHelperBinding
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.formatDistance

class HelpersAdapter(
    private val onCallClick: (HelperData) -> Unit,
    private val onNavigateClick: (HelperData) -> Unit
) : ListAdapter<HelperData, HelpersAdapter.HelperViewHolder>(HelperDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HelperViewHolder {
        val binding = ItemHelperBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return HelperViewHolder(binding)
    }

    override fun onBindViewHolder(holder: HelperViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class HelperViewHolder(
        private val binding: ItemHelperBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(helper: HelperData) {
            binding.apply {
                // Name
                tvName.text = helper.name

                // Profile photo
                if (!helper.profilePhotoUrl.isNullOrEmpty()) {
                    ivProfile.load(helper.profilePhotoUrl) {
                        transformations(CircleCropTransformation())
                        placeholder(R.drawable.ic_person_placeholder)
                        error(R.drawable.ic_person_placeholder)
                    }
                } else {
                    ivProfile.setImageResource(R.drawable.ic_person_placeholder)
                }

                // Status
                tvStatus.text = when (helper.status) {
                    Constants.ResponseStatus.ACCEPTED -> "On the way"
                    Constants.ResponseStatus.ARRIVED -> "Arrived"
                    else -> helper.status.replaceFirstChar { it.uppercase() }
                }

                tvStatus.setTextColor(
                    ContextCompat.getColor(
                        root.context,
                        when (helper.status) {
                            Constants.ResponseStatus.ACCEPTED -> R.color.info_blue
                            Constants.ResponseStatus.ARRIVED -> R.color.success_green
                            else -> R.color.text_secondary
                        }
                    )
                )

                // Distance and ETA
                val distanceText = helper.distanceKm.formatDistance()
                val etaText = helper.etaMinutes?.let { "$it min" } ?: ""
                tvDistance.text = if (etaText.isNotEmpty()) {
                    "$distanceText • ETA: $etaText"
                } else {
                    distanceText
                }

                // Trust score
                tvRating.text = String.format("%.1f ⭐", helper.trustScore)

                // Click listeners
                btnCall.setOnClickListener { onCallClick(helper) }
                btnNavigate.setOnClickListener { onNavigateClick(helper) }
            }
        }
    }

    class HelperDiffCallback : DiffUtil.ItemCallback<HelperData>() {
        override fun areItemsTheSame(oldItem: HelperData, newItem: HelperData): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: HelperData, newItem: HelperData): Boolean {
            return oldItem == newItem
        }
    }
}