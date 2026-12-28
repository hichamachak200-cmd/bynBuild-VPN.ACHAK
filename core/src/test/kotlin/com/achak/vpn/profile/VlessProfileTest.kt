package com.achak.vpn.profile

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertThrows

class VlessProfileTest {

    private val uuid = "123e4567-e89b-12d3-a456-426614174000"

    @Test
    fun parsesFullWebSocketTlsLink() {
        val p = VlessProfile.parse(
            "vless://$uuid@example.com:443?type=ws&security=tls&sni=cdn.example.com" +
                "&path=%2Fws&host=cdn.example.com#My%20Server"
        )
        assertEquals("example.com", p.host)
        assertEquals(443, p.port)
        assertEquals("ws", p.network)
        assertEquals("tls", p.security)
        assertEquals("cdn.example.com", p.sni)
        assertEquals("/ws", p.path)
        assertEquals("cdn.example.com", p.hostHeader)
        assertEquals("My Server", p.name)
        assertEquals(uuid, p.uuid)
    }

    @Test
    fun usesDefaultsWhenOptionalPartsMissing() {
        val p = VlessProfile.parse("vless://$uuid@203.0.113.7:80")
        assertEquals("tcp", p.network)
        assertEquals("none", p.security)
        assertEquals("203.0.113.7:80", p.name)
    }

    @Test
    fun rejectsNonVlessScheme() {
        assertThrows(ProfileParseException::class.java) {
            VlessProfile.parse("vmess://$uuid@example.com:443")
        }
    }

    @Test
    fun rejectsInvalidUuid() {
        assertThrows(ProfileParseException::class.java) {
            VlessProfile.parse("vless://not-a-uuid@example.com:443")
        }
    }

    @Test
    fun rejectsInvalidPort() {
        assertThrows(ProfileParseException::class.java) {
            VlessProfile.parse("vless://$uuid@example.com:0")
        }
        assertThrows(ProfileParseException::class.java) {
            VlessProfile.parse("vless://$uuid@example.com")
        }
    }

    @Test
    fun rejectsUnsupportedNetworkAndSecurity() {
        assertThrows(ProfileParseException::class.java) {
            VlessProfile.parse("vless://$uuid@example.com:443?type=quic")
        }
        assertThrows(ProfileParseException::class.java) {
            VlessProfile.parse("vless://$uuid@example.com:443?security=ssl9")
        }
    }

    @Test
    fun realityRequiresPublicKey() {
        assertThrows(ProfileParseException::class.java) {
            VlessProfile.parse("vless://$uuid@example.com:443?security=reality&sni=x.com")
        }
        val ok = VlessProfile.parse(
            "vless://$uuid@example.com:443?security=reality&sni=x.com&pbk=abc123"
        )
        assertEquals("abc123", ok.publicKey)
    }

    @Test
    fun exportThenParseRoundTrips() {
        val original = VlessProfile(
            name = "Test Server 1",
            uuid = uuid,
            host = "a.example.com",
            port = 443,
            network = "ws",
            security = "tls",
            sni = "a.example.com",
            path = "/chat",
        )
        val parsed = VlessProfile.parse(original.toLink())
        assertEquals(original, parsed)
    }
}
