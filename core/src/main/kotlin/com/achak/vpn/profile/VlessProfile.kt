package com.achak.vpn.profile

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class ProfileParseException(message: String) : IllegalArgumentException(message)

/**
 * A VLESS server profile parsed from a vless:// share link.
 * Secrets (uuid, publicKey) stay in memory here; persistence is handled by the storage layer.
 */
data class VlessProfile(
    val name: String,
    val uuid: String,
    val host: String,
    val port: Int,
    val network: String = "tcp",
    val security: String = "none",
    val sni: String? = null,
    val flow: String? = null,
    val path: String? = null,
    val hostHeader: String? = null,
    val fingerprint: String? = null,
    val publicKey: String? = null,
    val shortId: String? = null,
) {

    fun toLink(): String {
        val params = buildList {
            add("type" to network)
            add("security" to security)
            sni?.let { add("sni" to it) }
            flow?.let { add("flow" to it) }
            path?.let { add("path" to it) }
            hostHeader?.let { add("host" to it) }
            fingerprint?.let { add("fp" to it) }
            publicKey?.let { add("pbk" to it) }
            shortId?.let { add("sid" to it) }
        }
        val query = params.joinToString("&") { (k, v) -> "$k=${encode(v)}" }
        return "vless://$uuid@$host:$port?$query#${encode(name)}"
    }

    companion object {
        private val UUID_RE = Regex(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
        )
        private val NETWORKS = setOf("tcp", "ws", "grpc")
        private val SECURITIES = setOf("none", "tls", "reality")

        fun parse(link: String): VlessProfile {
            val trimmed = link.trim()
            if (!trimmed.startsWith("vless://", ignoreCase = true)) {
                throw ProfileParseException("not_vless_link")
            }
            val uri = try {
                URI(trimmed)
            } catch (e: Exception) {
                throw ProfileParseException("malformed_link")
            }

            val uuid = uri.userInfo?.takeIf { UUID_RE.matches(it) }
                ?: throw ProfileParseException("invalid_uuid")
            val host = uri.host?.takeIf { it.isNotBlank() }
                ?: throw ProfileParseException("missing_host")
            val port = uri.port
            if (port !in 1..65535) throw ProfileParseException("invalid_port")

            val q = parseQuery(uri.rawQuery)
            val network = q["type"] ?: "tcp"
            val security = q["security"] ?: "none"
            if (network !in NETWORKS) throw ProfileParseException("unsupported_network")
            if (security !in SECURITIES) throw ProfileParseException("unsupported_security")

            val publicKey = q["pbk"]
            if (security == "reality" && publicKey.isNullOrBlank()) {
                throw ProfileParseException("reality_requires_pbk")
            }

            return VlessProfile(
                name = uri.fragment?.takeIf { it.isNotBlank() } ?: "$host:$port",
                uuid = uuid,
                host = host,
                port = port,
                network = network,
                security = security,
                sni = q["sni"],
                flow = q["flow"],
                path = q["path"],
                hostHeader = q["host"],
                fingerprint = q["fp"],
                publicKey = publicKey,
                shortId = q["sid"],
            )
        }

        private fun parseQuery(raw: String?): Map<String, String> {
            if (raw.isNullOrEmpty()) return emptyMap()
            return raw.split('&')
                .mapNotNull { part ->
                    val i = part.indexOf('=')
                    if (i <= 0) null
                    else decode(part.substring(0, i)) to decode(part.substring(i + 1))
                }
                .toMap()
        }

        private fun encode(s: String): String =
            URLEncoder.encode(s, StandardCharsets.UTF_8.name()).replace("+", "%20")

        private fun decode(s: String): String =
            URLDecoder.decode(s, StandardCharsets.UTF_8.name())
    }
}
