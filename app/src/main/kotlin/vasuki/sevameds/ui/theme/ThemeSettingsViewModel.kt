package vasuki.sevameds.ui.theme

import android.app.Application
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val Application.themeDataStore by preferencesDataStore(name = "theme_settings")
private val themeKey = stringPreferencesKey("theme")

data class ThemeSettingsState(
    val preference: ThemePreference? = null,
    val error: ThemeSettingsError? = null
)

enum class ThemeSettingsError { LOAD, SAVE }

class ThemeSettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val dataStore = application.themeDataStore
    private val changes = Channel<ThemePreference>(Channel.UNLIMITED)
    private val mutableState = MutableStateFlow(ThemeSettingsState())
    val state = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                val preferences = dataStore.data.first()
                mutableState.update { it.copy(preference = ThemePreference.fromStorage(preferences[themeKey])) }
            } catch (error: IOException) {
                mutableState.update { it.copy(preference = ThemePreference.AUTO, error = ThemeSettingsError.LOAD) }
            }
            for (preference in changes) {
                try {
                    dataStore.edit { it[themeKey] = preference.storageKey }
                    mutableState.update { it.copy(preference = preference) }
                } catch (error: IOException) {
                    mutableState.update { it.copy(error = ThemeSettingsError.SAVE) }
                }
            }
        }
    }

    fun select(preference: ThemePreference) {
        changes.trySend(preference)
    }

    fun clearError() {
        mutableState.update { it.copy(error = null) }
    }
}
