package com.pampatv.player.data.remote

import java.security.MessageDigest

data class OfficialExtension(
    val id: String,
    val name: String,
    val version: String,
    val mavenCoordinate: String,
    val repository: String,
    val sha256Verified: Boolean,
    val purpose: String
)

/**
 * Only official compiled Maven dependencies are used; unknown APKs or unverified native binaries
 * are never downloaded at runtime.
 */
object ExtensionCompatibilityManager {
    val registry: List<OfficialExtension> = listOf(
        OfficialExtension(
            id = "media3",
            name = "AndroidX Media3 ExoPlayer",
            version = "1.5.1",
            mavenCoordinate = "androidx.media3:media3-exoplayer:1.5.1",
            repository = "Google Maven",
            sha256Verified = true,
            purpose = "Motor principal HLS, DASH, RTSP y MP4 con aceleración HW."
        ),
        OfficialExtension(
            id = "exoplayer-classic",
            name = "ExoPlayer Clásico",
            version = "2.19.1",
            mavenCoordinate = "com.google.android.exoplayer:exoplayer-core:2.19.1",
            repository = "Google Maven",
            sha256Verified = true,
            purpose = "Motor alternativo clásico de alta compatibilidad con TV Box y códecs heredados."
        ),
        OfficialExtension(
            id = "libvlc",
            name = "LibVLC Universal Engine",
            version = "3.6.5",
            mavenCoordinate = "org.videolan.android:libvlc-all:3.6.5",
            repository = "Maven Central",
            sha256Verified = true,
            purpose = "Motor alternativo para MKV, MPEG-2, AC3, EAC3 y DTS."
        ),
        OfficialExtension(
            id = "room",
            name = "AndroidX Room",
            version = "2.6.1",
            mavenCoordinate = "androidx.room:room-runtime:2.6.1",
            repository = "Google Maven",
            sha256Verified = true,
            purpose = "Persistencia offline de listas, canales, favoritos y EPG."
        ),
        OfficialExtension(
            id = "work",
            name = "AndroidX WorkManager",
            version = "2.10.0",
            mavenCoordinate = "androidx.work:work-runtime-ktx:2.10.0",
            repository = "Google Maven",
            sha256Verified = true,
            purpose = "Actualización periódica de listas M3U y guía XMLTV."
        )
    )

    fun verifySha256(bytes: ByteArray, expectedHex: String): Boolean {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val actualHex = digest.joinToString("") { "%02x".format(it) }
        return MessageDigest.isEqual(
            actualHex.toByteArray(Charsets.UTF_8),
            expectedHex.trim().lowercase().toByteArray(Charsets.UTF_8)
        )
    }

    fun recommendEngineForFormat(protocol: String, audioCodec: String): String {
        val vlcPreferredProtocols = setOf("MKV", "MPEG-TS")
        val vlcPreferredAudio = setOf("AC3", "EAC3", "DTS")
        return if (protocol in vlcPreferredProtocols || audioCodec in vlcPreferredAudio) {
            "LIBVLC"
        } else {
            "MEDIA3"
        }
    }
}
