package com.example.notchtouch.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.notchtouch.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TopGestureViewModel @Inject constructor(
    private val repository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.settings.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings()
    )

    val onboardingComplete: StateFlow<Boolean> = repository.onboardingComplete.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), true
    )

    val appProfiles: StateFlow<List<AppGestureProfile>> = repository.appProfiles.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    fun assignAction(gesture: GestureType, action: GestureAction) {
        viewModelScope.launch { repository.setGestureAction(gesture, action) }
    }

    fun setGestureEnabled(gesture: GestureType, enabled: Boolean) {
        viewModelScope.launch { repository.setGestureEnabled(gesture, enabled) }
    }

    fun updateArea(config: GestureAreaConfig) {
        viewModelScope.launch { repository.setAreaConfig(config) }
    }

    fun updateSmart(smart: SmartFeatures) {
        viewModelScope.launch { repository.setSmartFeatures(smart) }
    }

    fun setAutoStart(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoStart(enabled) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { repository.setOnboardingComplete(true) }
    }

    fun saveAppProfile(profile: AppGestureProfile) {
        viewModelScope.launch { repository.saveAppProfile(profile) }
    }

    fun deleteAppProfile(packageName: String) {
        viewModelScope.launch { repository.deleteAppProfile(packageName) }
    }

    fun saveMacro(macro: com.example.notchtouch.domain.GestureMacro) {
        viewModelScope.launch { repository.saveMacro(macro) }
    }

    fun deleteMacro(id: String) {
        viewModelScope.launch { repository.deleteMacro(id) }
    }
}
