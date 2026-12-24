package com.agon.app.server

import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight in-memory session manager for the browser-based Admin Panel login.
 * Issues a random opaque token stored as an HttpOnly cookie on successful
 * username/password authentication, and validates it on every subsequent
 * request to any admin route (e.g. /admin/dashboard).
 */
class AdminSessionManager {

    private val sessions = ConcurrentHashMap<String, Long>() // token -> expiry epoch millis
    private val random = SecureRandom()

    fun createSession(): String {
        val bytes = ByteArray(24)
        random.nextBytes(bytes)
        val token = bytes.joinToString("") { "%02x".format(it) }
        sessions[token] = System.currentTimeMillis() + SESSION_DURATION_MS
        return token
    }

    fun isValid(token: String?): Boolean {
        if (token.isNullOrBlank()) return false
        val expiry = sessions[token] ?: return false
        if (System.currentTimeMillis() > expiry) {
            sessions.remove(token)
            return false
        }
        // Sliding expiration: extend session on activity
        sessions[token] = System.currentTimeMillis() + SESSION_DURATION_MS
        return true
    }

    fun invalidate(token: String?) {
        if (!token.isNullOrBlank()) {
            sessions.remove(token)
        }
    }

    companion object {
        const val SESSION_DURATION_MS = 12 * 60 * 60 * 1000L // 12 hours
        const val COOKIE_NAME = "mt_admin_session"
    }
}
