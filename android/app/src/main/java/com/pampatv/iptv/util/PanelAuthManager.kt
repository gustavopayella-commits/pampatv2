package com.pampatv.iptv.util

import java.security.MessageDigest

/**
 * Verifies the permanent immutable password for the "Listas IPTV" panel
 * using a salted SHA-256 hash. Cannot be modified or reset from the app.
 */
object PanelAuthManager {
    private const val FIXED_SALT = "PEAlHz4iUVEK99Bq+5+TiA=="
    private const val FIXED_HASH = "1e1ea9aa89dbff02aa954e7388791a5fb5eb4522b93e9c39d430bcf654193fcc"

    fun verifyPassword(password: String): Boolean {
        val digest = MessageDigest.getInstance("SHA-256")
        val computed = digest.digest("$FIXED_SALT:$password".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return MessageDigest.isEqual(computed.toByteArray(), FIXED_HASH.toByteArray())
    }
}
