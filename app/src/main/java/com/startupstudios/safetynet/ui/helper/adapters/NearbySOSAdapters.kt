package com.startupstudios.safetynet.ui.helper.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.data.remote.dto.response.NearbySOSData
import com.startupstudios.safetynet.databinding.ItemNearbySosBinding
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.formatDistance

class NearbySOSAdapter(
    private val onItemClick: (NearbySOSData) -> Unit
) : ListAdapter<NearbySOSData, NearbySOSAdapter.NearbySOSViewHolder>(NearbySosDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NearbySOSViewHolder {
        val binding = ItemNearbySosBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return NearbySOSViewHolder(binding)
    }

    override fun onBindViewHolder(holder: NearbySOSViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class NearbySOSViewHolder(
        private val binding: ItemNearbySosBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(sos: NearbySOSData) {
            binding.apply {
                // SOS Type with emoji
                val (emoji, typeName, color) = when (sos.sosType) {
                    Constants.SOSType.MEDICAL -> Triple("🏥", "Medical", R.color.info_blue)
                    Constants.SOSType.ACCIDENT -> Triple("🚗", "Accident", R.color.warning_orange)
                    Constants.SOSType.HARASSMENT -> Triple("🚨", "Harassment", R.color.sos_red)
                    Constants.SOSType.FIRE -> Triple("🔥", "Fire", R.color.warning_orange)
                    Constants.SOSType.THEFT -> Triple("🦹", "Theft", R.color.text_primary)
                    Constants.SOSType.VIOLENCE -> Triple("⚠️", "Violence", R.color.sos_red)
                    else -> Triple("🆘", "Emergency", R.color.sos_red)
                }

                tvEmoji.text = emoji
                tvType.text = typeName
                tvType.setTextColor(ContextCompat.getColor(root.context, color))

                tvUserName.text = sos.userName
                tvDistance.text = sos.distanceKm.formatDistance()
                tvAddress.text = sos.address ?: "Location shared"

                root.setOnClickListener { onItemClick(sos) }
            }
        }
    }

    class NearbySosDiffCallback : DiffUtil.ItemCallback<NearbySOSData>() {
        override fun areItemsTheSame(oldItem: NearbySOSData, newItem: NearbySOSData): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: NearbySOSData, newItem: NearbySOSData): Boolean {
            return oldItem == newItem
        }
    }
}