package com.tharun.mymusic.data.remote.youtube

import okhttp3.Request
import java.security.MessageDigest

object YouTubeAccountAuthHelper {
    private const val ORIGIN = "https://music.youtube.com"

    fun parseCookies(cookieString: String): Map<String, String> {
        if (cookieString.isBlank()) return emptyMap()
        return cookieString.split(";")
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx > 0) {
                    val key = part.substring(0, idx).trim()
                    val value = part.substring(idx + 1).trim()
                    if (key.isNotEmpty()) key to value else null
                } else {
                    null
                }
            }
            .toMap()
    }

    fun extractSapisid(cookieString: String): String? {
        val cookies = parseCookies(cookieString)
        return cookies["SAPISID"]
            ?: cookies["__Secure-3PAPISID"]
            ?: cookies["__Secure-1PAPISID"]
    }

    fun hasValidSessionCookie(cookieString: String): Boolean {
        val cookies = parseCookies(cookieString)
        val hasSapisid = extractSapisid(cookieString)?.isNotBlank() == true
        val hasSession = cookies.containsKey("SID") ||
            cookies.containsKey("SSID") ||
            cookies.containsKey("__Secure-3PSID") ||
            cookies.containsKey("LOGIN_INFO")
        return hasSapisid && hasSession
    }

    fun buildSapisidHash(sapisid: String, origin: String = ORIGIN, timestampSeconds: Long = System.currentTimeMillis() / 1000L): String {
        val input = "$timestampSeconds $sapisid $origin"
        val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${timestampSeconds}_$hex"
    }

    fun Request.Builder.applyYouTubeAuth(cookie: String, visitorData: String = ""): Request.Builder {
        if (cookie.isBlank()) return this
        header("Cookie", cookie)
        header("X-Origin", ORIGIN)
        header("Origin", ORIGIN)
        header("X-Goog-AuthUser", "0")
        if (visitorData.isNotBlank()) {
            header("X-Goog-Visitor-Id", visitorData)
        }
        val sapisid = extractSapisid(cookie)
        if (!sapisid.isNullOrBlank()) {
            header("Authorization", buildSapisidHash(sapisid))
        }
        return this
    }
}
