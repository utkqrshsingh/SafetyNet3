package com.startupstudios.safetynet.data.remote.api

import com.startupstudios.safetynet.data.remote.dto.request.*
import com.startupstudios.safetynet.data.remote.dto.response.*
import retrofit2.Response
import retrofit2.http.*

interface ContactApi {

    @GET("contacts")
    suspend fun getContacts(): Response<ContactsListResponse>

    @POST("contacts")
    suspend fun addContact(@Body request: AddContactRequest): Response<ContactResponse>

    @PUT("contacts/{contactId}")
    suspend fun updateContact(
        @Path("contactId") contactId: String,
        @Body request: UpdateContactRequest
    ): Response<ContactResponse>

    @DELETE("contacts/{contactId}")
    suspend fun deleteContact(@Path("contactId") contactId: String): Response<ApiResponse>

    @PUT("contacts/reorder")
    suspend fun reorderContacts(@Body request: ReorderContactsRequest): Response<ApiResponse>
}