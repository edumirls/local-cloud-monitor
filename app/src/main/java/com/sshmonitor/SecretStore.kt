package com.sshmonitor

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SecretStore(context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val prefs = EncryptedSharedPreferences.create(context, "ssh_profiles",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    fun load(): List<ServerProfile> = runCatching { json.decodeFromString<List<ServerProfile>>(prefs.getString("profiles", "[]")!!) }.getOrDefault(emptyList())
    fun save(items: List<ServerProfile>) { prefs.edit().putString("profiles", json.encodeToString(items)).apply() }
    fun loadDashboard(): DashboardPrefs = runCatching { json.decodeFromString<DashboardPrefs>(prefs.getString("dashboard", "")!!) }.getOrDefault(DashboardPrefs())
    fun saveDashboard(value: DashboardPrefs) { prefs.edit().putString("dashboard", json.encodeToString(value)).apply() }
}
