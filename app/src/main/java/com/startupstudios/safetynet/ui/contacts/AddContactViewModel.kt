package com.startupstudios.safetynet.ui.contacts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.startupstudios.safetynet.data.remote.dto.response.ContactData
import com.startupstudios.safetynet.data.repository.ContactRepository
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AddContactViewModel @Inject constructor(
    private val contactRepository: ContactRepository
) : ViewModel() {

    private val _saveState = MutableSharedFlow<Resource<ContactData>>()
    val saveState: SharedFlow<Resource<ContactData>> = _saveState

    fun addContact(name: String, phone: String, relationship: String) {
        viewModelScope.launch {
            contactRepository.addContact(name, phone, relationship).collect { result ->
                _saveState.emit(result)
            }
        }
    }

    fun updateContact(
        contactId: String,
        name: String,
        phone: String,
        relationship: String
    ) {
        viewModelScope.launch {
            contactRepository.updateContact(
                contactId = contactId,
                name = name,
                phone = phone,
                relationship = relationship
            ).collect { result ->
                _saveState.emit(result)
            }
        }
    }
}