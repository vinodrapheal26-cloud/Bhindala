package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Per-device visibility preferences allowing users to hide unused health/sleep/alarm modules from Home.
 */
data class DashboardModuleVisibility(
    val showSmartSleep: Boolean = true,
    val showHydration: Boolean = true,
    val showNutrition: Boolean = true,
    val showPeriod: Boolean = true,
    val showEmotion: Boolean = true,
    val showAlarms: Boolean = true
)

object DashboardModulePrefs {
    private const val PREFS_NAME = "bhindla_dashboard_modules"
    private val _state = MutableStateFlow(DashboardModuleVisibility())
    val state: StateFlow<DashboardModuleVisibility> = _state.asStateFlow()

    fun load(context: Context, userId: String): DashboardModuleVisibility {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val p = "${userId}_"
        val loaded = DashboardModuleVisibility(
            showSmartSleep = prefs.getBoolean("${p}smart_sleep", true),
            showHydration = prefs.getBoolean("${p}hydration", true),
            showNutrition = prefs.getBoolean("${p}nutrition", true),
            showPeriod = prefs.getBoolean("${p}period", true),
            showEmotion = prefs.getBoolean("${p}emotion", true),
            showAlarms = prefs.getBoolean("${p}alarms", true)
        )
        _state.value = loaded
        return loaded
    }

    fun update(
        context: Context,
        userId: String,
        transform: (DashboardModuleVisibility) -> DashboardModuleVisibility
    ): DashboardModuleVisibility {
        val current = load(context, userId)
        val updated = transform(current)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val p = "${userId}_"
        prefs.edit()
            .putBoolean("${p}smart_sleep", updated.showSmartSleep)
            .putBoolean("${p}hydration", updated.showHydration)
            .putBoolean("${p}nutrition", updated.showNutrition)
            .putBoolean("${p}period", updated.showPeriod)
            .putBoolean("${p}emotion", updated.showEmotion)
            .putBoolean("${p}alarms", updated.showAlarms)
            .apply()
        _state.value = updated
        return updated
    }
}
