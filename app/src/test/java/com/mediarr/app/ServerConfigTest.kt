package com.mediarr.app

import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerConfigTest {

    @Test
    fun resolvesDefaultPortsFromTailscaleIp() {
        val config = ServerConfig(tailscaleHost = "100.92.14.55")
        assertEquals("http://100.92.14.55:8096", config.resolveBaseUrl(ServiceType.JELLYFIN))
        assertEquals("http://100.92.14.55:5055", config.resolveBaseUrl(ServiceType.JELLYSEERR))
        assertEquals("http://100.92.14.55:8989", config.resolveBaseUrl(ServiceType.SONARR))
        assertEquals("http://100.92.14.55:7878", config.resolveBaseUrl(ServiceType.RADARR))
        assertEquals("http://100.92.14.55:6767", config.resolveBaseUrl(ServiceType.BAZARR))
        assertEquals("http://100.92.14.55:9696", config.resolveBaseUrl(ServiceType.PROWLARR))
        assertEquals("http://100.92.14.55:8080", config.resolveBaseUrl(ServiceType.DOWNLOADER))
    }

    @Test
    fun resolvesMagicDnsWithHttpsToggle() {
        val config = ServerConfig(
            tailscaleHost = "homeserver.tail42abc.ts.net/",
            useHttps = true,
        )
        assertEquals("https://homeserver.tail42abc.ts.net:8096", config.resolveBaseUrl(ServiceType.JELLYFIN))
        assertEquals("https://homeserver.tail42abc.ts.net:6767", config.resolveBaseUrl(ServiceType.BAZARR))
    }

    @Test
    fun customBaseUrlOverridesTailscaleHostAndPort() {
        val config = ServerConfig(tailscaleHost = "100.64.0.10").withServiceUpdate(ServiceType.JELLYFIN) {
            it.copy(customBaseUrl = "https://jellyfin.myserver.ts.net/")
        }
        assertEquals("https://jellyfin.myserver.ts.net", config.resolveBaseUrl(ServiceType.JELLYFIN))
        assertEquals("http://100.64.0.10:5055", config.resolveBaseUrl(ServiceType.JELLYSEERR))
    }

    @Test
    fun blankHostReturnsNullUnlessCustomUrlProvided() {
        val config = ServerConfig(tailscaleHost = "   ").withServiceUpdate(ServiceType.BAZARR) {
            it.copy(customBaseUrl = "100.70.1.2:6767")
        }
        assertNull(config.resolveBaseUrl(ServiceType.JELLYFIN))
        assertEquals("http://100.70.1.2:6767", config.resolveBaseUrl(ServiceType.BAZARR))
    }
}
