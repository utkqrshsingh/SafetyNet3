package com.startupstudios.safetynet.ui.contacts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.startupstudios.safetynet.data.local.db.entities.ContactEntity
import com.startupstudios.safetynet.data.remote.dto.response.ContactData
import com.startupstudios.safetynet.data.repository.ContactRepository
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ContactsViewModel @Inject constructor(
    private val contactRepository: ContactRepository
) : ViewModel() {

    val contacts: Flow<List<ContactEntity>> = contactRepository.getLocalContacts()

    private val _contactsState = MutableSharedFlow<Resource<List<ContactData>>>()
    val contactsState: SharedFlow<Resource<List<ContactData>>> = _contactsState

    private val _deleteState = MutableSharedFlow<Resource<Unit>>()
    val deleteState: SharedFlow<Resource<Unit>> = _deleteState

    private val _addUpdateState = MutableSharedFlow<Resource<ContactData>>()
    val addUpdateState: SharedFlow<Resource<ContactData>> = _addUpdateState

    var canAddMore: Boolean = true
        private set

    init {
        viewModelScope.launch {
            contacts.collectLatest { list ->
                canAddMore = list.size < Constants.Limits.MAX_EMERGENCY_CONTACTS
            }
        }
    }

    fun loadContacts() {
        viewModelScope.launch {
            contactRepository.getContacts().collect { result ->
                _contactsState.emit(result)
            }
        }
    }

    fun addContact(name: String, phone: String, relationship: String) {
        viewModelScope.launch {
            contactRepository.addContact(name, phone, relationship).collect { result ->
                _addUpdateState.emit(result)
            }
        }
    }

    fun updateContact(
        contactId: String,
        name: String?,
        phone: String?,
        relationship: String?
    ) {
        viewModelScope.launch {
            contactRepository.updateContact(contactId, name, phone, relationship).collect { result ->
                _addUpdateState.emit(result)
            }
        }
    }

    fun deleteContact(contactId: String) {
        viewModelScope.launch {
            contactRepository.deleteContact(contactId).collect { result ->
                _deleteState.emit(result)
            }
        }
    }
}