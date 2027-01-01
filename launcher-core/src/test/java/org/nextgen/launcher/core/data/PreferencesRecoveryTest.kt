package org.nextgen.launcher.core.data

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import java.io.IOException
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesRecoveryTest {
    @Test
    fun settingsKeepArrivingAfterAFailedRead() {
        val stored = preferencesOf(intPreferencesKey("grid_columns") to 7)
        var reads = 0
        val source = flow {
            if (reads++ == 0) throw IOException("busy")
            emit(stored)
        }
        assertEquals(listOf(emptyPreferences(), stored), runBlocking { source.withDefaultsWhileUnreadable(retryMs = 1).toList() })
    }
}
