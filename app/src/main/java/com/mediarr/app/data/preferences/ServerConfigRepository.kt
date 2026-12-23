package com.mediarr.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceEndpointConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiJson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.mediarrDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mediarr_server_config"
)

class ServerConfigRepository(private val context: Context) {

    private val configKey = stringPreferencesKey("server_config_json")

    val configFlow: Flow<ServerConfig> = context.mediarrDataStore.data.map { prefs ->
        val raw = prefs[configKey]
        if (raw.isNullOrBlank()) {
            ServerConfig()
        } else {
            runCatching { ApiJson.instance.decodeFromString<ServerConfig>(raw) }
                .getOrElse { ServerConfig() }
        }
    }

    suspend fun getCurrent(): ServerConfig = configFlow.first()

    suspend fun save(config: ServerConfig) {
        val encoded = ApiJson.instance.encodeToString(ServerConfig.serializer(), config)
        context.mediarrDataStore.edit { prefs ->
            prefs[configKey] = encoded
        }
    }

    suspend fun update(transform: (ServerConfig) -> ServerConfig) {
        context.mediarrDataStore.edit { prefs ->
            val current = prefs[configKey]?.let {
                runCatching { ApiJson.instance.decodeFromString<ServerConfig>(it) }.getOrNull()
            } ?: ServerConfig()
            val updated = transform(current)
            prefs[configKey] = ApiJson.instance.encodeToString(ServerConfig.serializer(), updated)
        }
    }

    suspend fun updateService(
        serviceType: ServiceType,
        transform: (ServiceEndpointConfig) -> ServiceEndpointConfig,
    ) {
        update { it.withServiceUpdate(serviceType, transform) }
    }

    suspend fun exportJson(): String {
        val current = getCurrent()
        return ApiJson.instance.encodeToString(ServerConfig.serializer(), current)
    }

    suspend fun importJson(json: String): Result<ServerConfig> {
        return runCatching {
            val decoded = ApiJson.instance.decodeFromString<ServerConfig>(json.trim())
            save(decoded)
            decoded
        }
    }
}
