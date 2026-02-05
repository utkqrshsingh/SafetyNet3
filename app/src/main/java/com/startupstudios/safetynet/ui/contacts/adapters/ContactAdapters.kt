package com.startupstudios.safetynet.ui.contacts.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.startupstudios.safetynet.data.local.db.entities.ContactEntity
import com.startupstudios.safetynet.databinding.ItemContactBinding

class ContactsAdapter(
    private val onCallClick: (ContactEntity) -> Unit,
    private val onEditClick: (ContactEntity) -> Unit,
    private val onDeleteClick: (ContactEntity) -> Unit
) : ListAdapter<ContactEntity, ContactsAdapter.ContactViewHolder>(ContactDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ContactViewHolder {
        val binding = ItemContactBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ContactViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ContactViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ContactViewHolder(
        private val binding: ItemContactBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(contact: ContactEntity) {
            binding.apply {
                tvPriority.text = contact.priority.toString()
                tvName.text = contact.name
                tvPhone.text = "+91 ${contact.phone}"
                tvRelationship.text = contact.relationship.replaceFirstChar { it.uppercase() }

                btnCall.setOnClickListener { onCallClick(contact) }
                btnEdit.setOnClickListener { onEditClick(contact) }
                btnDelete.setOnClickListener { onDeleteClick(contact) }
            }
        }
    }

    class ContactDiffCallback : DiffUtil.ItemCallback<ContactEntity>() {
        override fun areItemsTheSame(oldItem: ContactEntity, newItem: ContactEntity): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: ContactEntity, newItem: ContactEntity): Boolean {
            return oldItem == newItem
        }
    }
}