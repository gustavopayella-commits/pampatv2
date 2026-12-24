package com.pampatv.player.data.security

import java.security.MessageDigest

/**
 * Verifies admin panel access against the fixed salted SHA-256 hash.
 * The password cannot be changed from inside the application.
 */
class AdminAuthManager {
    private val salt = "pampatv-v1-salt"
    private val fixedHashHex = "f60a3f02687e11845d728480bd777b8ae16808b355b883d3808a632c53ae6dbc"

    fun isConfigured(): Boolean = true

    fun verify(rawPassword: String): Boolean {
        val actual = sha256Hex("$salt:$rawPassword")
        return MessageDigest.isEqual(
            fixedHashHex.toByteArray(Charsets.UTF_8),
            actual.toByteArray(Charsets.UTF_8)
        )
    }

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
