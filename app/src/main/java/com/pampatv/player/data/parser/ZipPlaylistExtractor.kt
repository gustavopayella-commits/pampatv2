package com.pampatv.player.data.parser

import java.io.InputStream
import java.util.zip.ZipInputStream

data class ExtractedZipEntry(
    val fileName: String,
    val content: String
)

/**
 * Safely extracts M3U/M3U8/TXT/XMLTV files from a ZIP archive while preventing Zip Slip
 * path traversal and enforcing a size limit.
 */
object ZipPlaylistExtractor {
    private val supportedExtensions = setOf("m3u", "m3u8", "txt", "xml")
    private const val MAX_ENTRY_BYTES = 16L * 1024L * 1024L

    fun extract(inputStream: InputStream): List<ExtractedZipEntry> {
        val results = mutableListOf<ExtractedZipEntry>()
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val safeName = entry.name.substringAfterLast('/').substringAfterLast('\\')
                val ext = safeName.substringAfterLast('.', "").lowercase()
                if (!entry.isDirectory && !entry.name.contains("..") && ext in supportedExtensions) {
                    val bytes = zis.readBytes()
                    if (bytes.size <= MAX_ENTRY_BYTES) {
                        results.add(ExtractedZipEntry(safeName, bytes.toString(Charsets.UTF_8)))
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return results
    }
}
