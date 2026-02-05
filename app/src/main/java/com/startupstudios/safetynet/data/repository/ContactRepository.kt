package com.startupstudios.safetynet.data.repository

import android.util.Log
import com.startupstudios.safetynet.data.local.db.dao.ContactDao
import com.startupstudios.safetynet.data.local.db.entities.ContactEntity
import com.startupstudios.safetynet.data.local.preferences.PreferenceManager
import com.startupstudios.safetynet.data.remote.api.ContactApi
import com.startupstudios.safetynet.data.remote.dto.request.*
import com.startupstudios.safetynet.data.remote.dto.response.*
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactRepository @Inject constructor(
    private val contactApi: ContactApi,
    private val contactDao: ContactDao,
    private val preferenceManager: PreferenceManager
) {
    companion object {
        private const val TAG = "ContactRepository"
    }

    // ==================== Get Contacts ====================

    fun getLocalContacts(): Flow<List<ContactEntity>> = contactDao.getAllContacts()

    fun getContacts(): Flow<Resource<List<ContactData>>> = flow {
        emit(Resource.Loading())
        try {
            val response = contactApi.getContacts()

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    // Cache to local DB
                    cacheContactsToLocal(data.contacts)
                    emit(Resource.Success(data.contacts))
                } else {
                    emit(Resource.Error("Failed to get contacts"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to get contacts"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Get contacts error", e)
        }
    }

    // ==================== Add Contact ====================

    fun addContact(
        name: String,
        phone: String,
        relationship: String
    ): Flow<Resource<ContactData>> = flow {
        emit(Resource.Loading())

        // Check limit
        val userId = preferenceManager.userId.first()
        val currentCount = userId?.let { contactDao.getContactCount(it) } ?: 0

        if (currentCount >= Constants.Limits.MAX_EMERGENCY_CONTACTS) {
            emit(Resource.Error("Maximum ${Constants.Limits.MAX_EMERGENCY_CONTACTS} contacts allowed"))
            return@flow
        }

        try {
            val request = AddContactRequest(
                name = name,
                phone = phone,
                relationship = relationship
            )
            val response = contactApi.addContact(request)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    // Save to local DB
                    saveContactToLocal(data.contact)
                    emit(Resource.Success(data.contact))
                    Log.d(TAG, "Contact added: ${data.contact.id}")
                } else {
                    emit(Resource.Error("Failed to add contact"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to add contact"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Add contact error", e)
        }
    }

    // ==================== Update Contact ====================

    fun updateContact(
        contactId: String,
        name: String? = null,
        phone: String? = null,
        relationship: String? = null,
        priority: Int? = null
    ): Flow<Resource<ContactData>> = flow {
        emit(Resource.Loading())
        try {
            val request = UpdateContactRequest(
                name = name,
                phone = phone,
                relationship = relationship,
                priority = priority
            )
            val response = contactApi.updateContact(contactId, request)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    // Update local DB
                    updateContactInLocal(data.contact)
                    emit(Resource.Success(data.contact))
                    Log.d(TAG, "Contact updated: $contactId")
                } else {
                    emit(Resource.Error("Failed to update contact"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to update contact"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Update contact error", e)
        }
    }

    // ==================== Delete Contact ====================

    fun deleteContact(contactId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            val response = contactApi.deleteContact(contactId)

            if (response.isSuccessful) {
                // Delete from local DB
                contactDao.deleteContactById(contactId)
                emit(Resource.Success(Unit))
                Log.d(TAG, "Contact deleted: $contactId")
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to delete contact"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Delete contact error", e)
        }
    }

    // ==================== Reorder Contacts ====================

    fun reorderContacts(contactIds: List<String>): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            val request = ReorderContactsRequest(contactIds = contactIds)
            val response = contactApi.reorderContacts(request)

            if (response.isSuccessful) {
                // Update local priorities
                contactIds.forEachIndexed { index, contactId ->
                    contactDao.getContactById(contactId)?.let { contact ->
                        contactDao.updateContact(contact.copy(priority = index + 1))
                    }
                }
                emit(Resource.Success(Unit))
                Log.d(TAG, "Contacts reordered")
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to reorder contacts"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
        }
    }

    // ==================== Get Contact Count ====================

    suspend fun getContactCount(): Int {
        val userId = preferenceManager.userId.first() ?: return 0
        return contactDao.getContactCount(userId)
    }

    suspend fun canAddMoreContacts(): Boolean {
        return getContactCount() < Constants.Limits.MAX_EMERGENCY_CONTACTS
    }

    // ==================== Helper Functions ====================

    private suspend fun cacheContactsToLocal(contacts: List<ContactData>) {
        val userId = preferenceManager.userId.first() ?: return

        val entities = contacts.map { contact ->
            ContactEntity(
                id = contact.id,
                userId = userId,
                name = contact.name,
                phone = contact.phone,
                relationship = contact.relationship,
                priority = contact.priority
            )
        }

        // Clear and insert fresh data
        contactDao.deleteAllContactsByUserId(userId)
        contactDao.insertContacts(entities)
    }

    private suspend fun saveContactToLocal(contact: ContactData) {
        val userId = preferenceManager.userId.first() ?: return
        val maxPriority = contactDao.getMaxPriority(userId) ?: 0

        val entity = ContactEntity(
            id = contact.id,
            userId = userId,
            name = contact.name,
            phone = contact.phone,
            relationship = contact.relationship,
            priority = contact.priority.takeIf { it > 0 } ?: (maxPriority + 1)
        )
        contactDao.insertContact(entity)
    }

    private suspend fun updateContactInLocal(contact: ContactData) {
        val userId = preferenceManager.userId.first() ?: return

        val entity = ContactEntity(
            id = contact.id,
            userId = userId,
            name = contact.name,
            phone = contact.phone,
            relationship = contact.relationship,
            priority = contact.priority
        )
        contactDao.updateContact(entity)
    }
}