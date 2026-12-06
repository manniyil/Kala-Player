package dev.kala.player.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.kala.player.model.LayoutMode
import dev.kala.player.model.SortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "kala_settings")

data class AppPrefs(
    val resumePlayback: Boolean = true,
    val autoRotate: Boolean = true,
    val seekIntervalSec: Int = 10,
    val controlsTimeoutSec: Int = 3,
    val defaultSpeed: Float = 1.0f,
    val layout: LayoutMode = LayoutMode.LIST,
    val sort: SortOrder = SortOrder.NAME,
    val doubleTapSeek: Boolean = true,
    val nightMode: Boolean = false,
    val enhance: Boolean = false,
    val soundEnhance: Boolean = false
)

class Prefs(private val context: Context) {
    private object K {
        val RESUME = booleanPreferencesKey("resume_playback")
        val ROTATE = booleanPreferencesKey("auto_rotate")
        val SEEK = intPreferencesKey("seek_interval_sec")
        val TIMEOUT = intPreferencesKey("controls_timeout_sec")
        val SPEED = floatPreferencesKey("default_speed")
        val LAYOUT = stringPreferencesKey("layout_mode")
        val SORT = stringPreferencesKey("sort_order")
        val DTAP = booleanPreferencesKey("double_tap_seek")
        val NIGHT = booleanPreferencesKey("night_mode")
        val ENHANCE = booleanPreferencesKey("enhance")
        val SOUND_ENHANCE = booleanPreferencesKey("sound_enhance")
    }

    val flow: Flow<AppPrefs> = context.dataStore.data.map { p ->
        AppPrefs(
            resumePlayback = p[K.RESUME] ?: true,
            autoRotate = p[K.ROTATE] ?: true,
            seekIntervalSec = p[K.SEEK] ?: 10,
            controlsTimeoutSec = p[K.TIMEOUT] ?: 3,
            defaultSpeed = p[K.SPEED] ?: 1.0f,
            layout = runCatching { LayoutMode.valueOf(p[K.LAYOUT] ?: "LIST") }.getOrDefault(LayoutMode.LIST),
            sort = runCatching { SortOrder.valueOf(p[K.SORT] ?: "NAME") }.getOrDefault(SortOrder.NAME),
            doubleTapSeek = p[K.DTAP] ?: true,
            nightMode = p[K.NIGHT] ?: false,
            enhance = p[K.ENHANCE] ?: false,
            soundEnhance = p[K.SOUND_ENHANCE] ?: false
        )
    }

    suspend fun setResume(v: Boolean) = context.dataStore.edit { it[K.RESUME] = v }
    suspend fun setRotate(v: Boolean) = context.dataStore.edit { it[K.ROTATE] = v }
    suspend fun setSeekInterval(v: Int) = context.dataStore.edit { it[K.SEEK] = v }
    suspend fun setTimeout(v: Int) = context.dataStore.edit { it[K.TIMEOUT] = v }
    suspend fun setSpeed(v: Float) = context.dataStore.edit { it[K.SPEED] = v }
    suspend fun setLayout(v: LayoutMode) = context.dataStore.edit { it[K.LAYOUT] = v.name }
    suspend fun setSort(v: SortOrder) = context.dataStore.edit { it[K.SORT] = v.name }
    suspend fun setDoubleTap(v: Boolean) = context.dataStore.edit { it[K.DTAP] = v }
    suspend fun setNightMode(v: Boolean) = context.dataStore.edit { it[K.NIGHT] = v }
    suspend fun setEnhance(v: Boolean) = context.dataStore.edit { it[K.ENHANCE] = v }
    suspend fun setSoundEnhance(v: Boolean) = context.dataStore.edit { it[K.SOUND_ENHANCE] = v }
}
