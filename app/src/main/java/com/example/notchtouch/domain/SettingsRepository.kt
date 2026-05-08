package com.example.notchtouch.domain

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>
    val onboardingComplete: Flow<Boolean>
    val appProfiles: Flow<List<AppGestureProfile>>

    suspend fun setGestureAction(gesture: GestureType, action: GestureAction)
    suspend fun setGestureEnabled(gesture: GestureType, enabled: Boolean)
    suspend fun setAreaConfig(config: GestureAreaConfig)
    suspend fun setSmartFeatures(smart: SmartFeatures)
    suspend fun setAutoStart(enabled: Boolean)
    suspend fun setOnboardingComplete(complete: Boolean)
    suspend fun saveAppProfile(profile: AppGestureProfile)
    suspend fun deleteAppProfile(packageName: String)
    suspend fun saveMacro(macro: GestureMacro)
    suspend fun deleteMacro(id: String)
}
