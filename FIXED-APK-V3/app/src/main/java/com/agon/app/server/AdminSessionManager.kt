package com.agon.app.server

import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory admin session tokens with a short idle/absolute lifetime.
 * Tokens are never logged and are dropped when the server stops.
 */
class AdminSessionManager {
    companion object {
        const val COOKIE_NAME: String = "mt_admin_session"
        private const val SESSION_TTL_MS: Long = 2 * 60 * 60 * 1000L
    }

    private data class Session(val createdAt: Long, var lastSeenAt: Long)

    private val sessions = ConcurrentHashMap<String, Session>()
    private val random = SecureRandom()

    fun createSession(): String {
        prune()
        val bytes = ByteArray(32)
        random.nextBytes(bytes)
        val token = bytes.joinToString("") { "%02x".format(it) }
        val now = System.currentTimeMillis()
        sessions[token] = Session(now, now)
        return token
    }

    fun isValid(token: String?): Boolean {
        if (token.isNullOrBlank()) return false
        val session = sessions[token] ?: return false
        val now = System.currentTimeMillis()
        if (now - session.createdAt > SESSION_TTL_MS || now - session.lastSeenAt > SESSION_TTL_MS) {
            sessions.remove(token)
            return false
        }
        session.lastSeenAt = now
        return true
    }

    fun invalidate(token: String?) {
        if (!token.isNullOrBlank()) sessions.remove(token)
    }

    private fun prune() {
        val now = System.currentTimeMillis()
        sessions.entries.removeIf { now - it.value.lastSeenAt > SESSION_TTL_MS }
    }
}
