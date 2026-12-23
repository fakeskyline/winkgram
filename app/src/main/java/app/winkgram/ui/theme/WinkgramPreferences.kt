package app.winkgram.ui.theme

import android.content.Context
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf

object WinkgramPreferences {
    private const val FILE = "winkgram-appearance"
    val theme = mutableStateOf("system")
    val accent = mutableStateOf("blue")
    val fontScale = mutableFloatStateOf(1f)
    private var initialized = false
    private var preferences: android.content.SharedPreferences? = null

    @Synchronized
    fun initialize(context: Context) {
        if (initialized) return
        preferences = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val p = preferences!!
        theme.value = p.getString("theme", "system") ?: "system"
        accent.value = p.getString("accent", "blue") ?: "blue"
        fontScale.floatValue = p.getFloat("font_scale", 1f).coerceIn(0.8f, 1.4f)
        initialized = true
    }

    fun setTheme(value: String) {
        theme.value = value
        preferences?.edit()?.putString("theme", value)?.apply()
    }

    fun setAccent(value: String) {
        accent.value = value
        preferences?.edit()?.putString("accent", value)?.apply()
    }

    fun setFontScale(value: Float) {
        val safe = value.coerceIn(0.8f, 1.4f)
        fontScale.floatValue = safe
        preferences?.edit()?.putFloat("font_scale", safe)?.apply()
    }
}
