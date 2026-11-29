package com.nevi.app

import android.content.Context
import android.content.SharedPreferences

object KeyManager {
    private const val PREF_NAME = "nevi_prefs"
    private const val KEY_API = "groq_api_key"

    fun saveApiKey(context: Context, key: String) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_API, key).apply()
    }

    fun getApiKey(context: Context): String? {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_API, null)
    }
}