package com.startupstudios.safetynet.ui.contacts

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.startupstudios.safetynet.data.local.db.entities.ContactEntity
import com.startupstudios.safetynet.databinding.FragmentContactsBinding
import com.startupstudios.safetynet.ui.common.BaseFragment
import com.startupstudios.safetynet.ui.contacts.adapters.ContactsAdapter
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ContactsFragment : BaseFragment<FragmentContactsBinding>() {

    private val viewModel: ContactsViewModel by viewModels()
    private lateinit var contactsAdapter: ContactsAdapter

    override fun getViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentContactsBinding {
        return FragmentContactsBinding.inflate(inflater, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupClickListeners()
        observeViewModel()

        viewModel.loadContacts()
    }

    private fun setupRecyclerView() {
        contactsAdapter = ContactsAdapter(
            onCallClick = { contact -> callContact(contact) },
            onEditClick = { contact -> editContact(contact) },
            onDeleteClick = { contact -> showDeleteConfirmation(contact) }
        )

        binding.rvContacts.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = contactsAdapter
        }
    }

    private fun setupClickListeners() {
        binding.btnAddContact.setOnClickListener {
            if (viewModel.canAddMore) {
                startActivity(Intent(requireContext(), AddContactActivity::class.java))
            } else {
                showToast("Maximum ${Constants.Limits.MAX_EMERGENCY_CONTACTS} contacts allowed")
            }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.contacts.collectLatest { contacts ->
                updateUI(contacts)
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.contactsState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        binding.progressBar.visibility = View.VISIBLE
                    }
                    is Resource.Success -> {
                        binding.progressBar.visibility = View.GONE
                    }
                    is Resource.Error -> {
                        binding.progressBar.visibility = View.GONE
                        showToast(result.message ?: "Failed to load contacts")
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.deleteState.collectLatest { result ->
                when (result) {
                    is Resource.Success -> {
                        showToast("Contact deleted")
                    }
                    is Resource.Error -> {
                        showToast(result.message ?: "Failed to delete contact")
                    }
                    else -> {}
                }
            }
        }
    }

    private fun updateUI(contacts: List<ContactEntity>) {
        val count = contacts.size
        val max = Constants.Limits.MAX_EMERGENCY_CONTACTS

        binding.tvContactCount.text = "$count of $max contacts added"
        binding.btnAddContact.isEnabled = count < max

        if (contacts.isEmpty()) {
            binding.llEmptyState.visibility = View.VISIBLE
            binding.rvContacts.visibility = View.GONE
        } else {
            binding.llEmptyState.visibility = View.GONE
            binding.rvContacts.visibility = View.VISIBLE
            contactsAdapter.submitList(contacts)
        }
    }

    private fun callContact(contact: ContactEntity) {
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:+91${contact.phone}")
        }
        startActivity(intent)
    }

    private fun editContact(contact: ContactEntity) {
        val intent = Intent(requireContext(), AddContactActivity::class.java).apply {
            putExtra(Constants.Extra.CONTACT_ID, contact.id)
        }
        startActivity(intent)
    }

    private fun showDeleteConfirmation(contact: ContactEntity) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Delete Contact")
            .setMessage("Are you sure you want to remove ${contact.name} from your emergency contacts?")
            .setPositiveButton("Delete") { _, _ ->
                viewModel.deleteContact(contact.id)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadContacts()
    }
}