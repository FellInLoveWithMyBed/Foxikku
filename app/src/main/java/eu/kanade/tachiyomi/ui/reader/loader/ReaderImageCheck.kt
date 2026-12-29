package eu.kanade.tachiyomi.ui.reader.loader

import java.io.File
import java.io.IOException

/**
 * Returns true when the first bytes belong to an image format the reader can decode.
 * A 200 response with HTML or no bytes must not be cached and shown as a loaded page.
 */
internal fun isImageHeader(header: ByteArray): Boolean {
    if (header.size >= 3 &&
        header[0] == 0xFF.toByte() &&
        header[1] == 0xD8.toByte() &&
        header[2] == 0xFF.toByte()
    ) {
        return true // JPEG
    }
    if (header.size >= 8 &&
        header[0] == 0x89.toByte() &&
        header[1] == 'P'.code.toByte() &&
        header[2] == 'N'.code.toByte() &&
        header[3] == 'G'.code.toByte()
    ) {
        return true // PNG
    }
    if (header.size >= 6) {
        val text = header.copyOfRange(0, 6).toString(Charsets.US_ASCII)
        if (text == "GIF87a" || text == "GIF89a") {
            return true // GIF
        }
    }
    if (header.size >= 12 &&
        header.copyOfRange(0, 4).toString(Charsets.US_ASCII) == "RIFF" &&
        header.copyOfRange(8, 12).toString(Charsets.US_ASCII) == "WEBP"
    ) {
        return true // WebP
    }
    if (header.size >= 12 && header.copyOfRange(4, 8).toString(Charsets.US_ASCII) == "ftyp") {
        val brand = header.copyOfRange(8, 12).toString(Charsets.US_ASCII)
        if (brand == "avif" || brand == "avis" || brand == "heic" || brand == "heix" || brand == "mif1") {
            return true // AVIF / HEIF
        }
    }
    if (header.size >= 2 && header[0] == 'B'.code.toByte() && header[1] == 'M'.code.toByte()) {
        return true // BMP
    }
    return false
}

/**
 * Returns true when the cached file exists and its first bytes are a known image header.
 */
internal fun isValidImageFile(file: File): Boolean {
    return try {
        if (!file.isFile || file.length() == 0L) return false
        file.inputStream().use { stream ->
            val buffer = ByteArray(16)
            val read = stream.read(buffer)
            read > 0 && isImageHeader(buffer.copyOf(read))
        }
    } catch (e: IOException) {
        false
    }
}
