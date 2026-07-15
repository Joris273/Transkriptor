package de.jh.transkriptor

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Verschlüsselte Ablage für API-Key und Modellwahl (AES-256, Android Keystore).
 */
object SecureStore {

    const val DEFAULT_MODEL = "gemini-2.5-flash"

    private const val PREFS = "transkriptor_secure"
    private const val KEY_API = "gemini_api_key"
    private const val KEY_MODEL = "gemini_model"

    private fun prefs(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            PREFS,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun apiKey(context: Context): String =
        prefs(context).getString(KEY_API, "") ?: ""

    fun saveApiKey(context: Context, key: String) =
        prefs(context).edit().putString(KEY_API, key.trim()).apply()

    fun model(context: Context): String =
        prefs(context).getString(KEY_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL

    fun saveModel(context: Context, model: String) =
        prefs(context).edit().putString(KEY_MODEL, model).apply()
}
