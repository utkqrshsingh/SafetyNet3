package com.startupstudios.safetynet.ui.helper

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.startupstudios.safetynet.data.remote.dto.response.HelperProfileData
import com.startupstudios.safetynet.data.repository.HelperRepository
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RegisterHelperViewModel @Inject constructor(
    private val helperRepository: HelperRepository
) : ViewModel() {

    private val _registerState = MutableSharedFlow<Resource<HelperProfileData>>()
    val registerState: SharedFlow<Resource<HelperProfileData>> = _registerState

    fun registerAsHelper(skills: List<String>, radiusKm: Int) {
        viewModelScope.launch {
            helperRepository.registerAsHelper(skills, radiusKm).collect { result ->
                _registerState.emit(result)
            }
        }
    }
}