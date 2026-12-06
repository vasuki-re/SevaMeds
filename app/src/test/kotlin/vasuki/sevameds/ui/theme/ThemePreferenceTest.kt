package vasuki.sevameds.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePreferenceTest {
    @Test
    fun autoFollowsDeviceTheme() {
        assertFalse(ThemePreference.AUTO.isDark(false))
        assertTrue(ThemePreference.AUTO.isDark(true))
    }

    @Test
    fun explicitPreferencesOverrideDeviceTheme() {
        assertFalse(ThemePreference.LIGHT.isDark(false))
        assertFalse(ThemePreference.LIGHT.isDark(true))
        assertTrue(ThemePreference.DARK.isDark(false))
        assertTrue(ThemePreference.DARK.isDark(true))
    }

    @Test
    fun storedValuesRoundTripAndUnknownValuesDefaultToAuto() {
        ThemePreference.entries.forEach { preference ->
            assertEquals(preference, ThemePreference.fromStorage(preference.storageKey))
        }
        assertEquals(ThemePreference.AUTO, ThemePreference.fromStorage(null))
        assertEquals(ThemePreference.AUTO, ThemePreference.fromStorage("unknown"))
    }
}
