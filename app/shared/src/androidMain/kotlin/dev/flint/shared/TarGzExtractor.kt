package dev.flint.shared

import android.system.Os
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import org.tukaani.xz.XZInputStream

/**
 * Lightweight POSIX/USTAR `.tar.gz` and `.tar.xz` extractor for Android rootfs bootstrapping.
 * Preserves symlinks and executable permissions without external native tools.
 */
internal object TarGzExtractor {
    private const val BLOCK_SIZE = 512

    fun extract(
        archiveFile: File,
        destDir: File,
        isXz: Boolean = false,
        stripComponents: Int = 0,
        onEntry: (extractedEntries: Int) -> Unit = {},
    ) {
        destDir.mkdirs()
        val canonicalDest = destDir.canonicalPath
        var entries = 0

        val rawStream = BufferedInputStream(FileInputStream(archiveFile), 64 * 1024)
        val tarStream: InputStream = if (isXz) XZInputStream(rawStream) else GZIPInputStream(rawStream)
        tarStream.use { tar ->
            val header = ByteArray(BLOCK_SIZE)
            var pendingLongName: String? = null
            var pendingLongLink: String? = null

            while (true) {
                if (!readFully(tar, header)) break
                if (header.all { it == 0.toByte() }) break

                val rawName = readString(header, 0, 100)
                val prefix = readString(header, 345, 155)
                val defaultName = if (prefix.isNotEmpty()) "$prefix/$rawName" else rawName
                val rawEntryName = (pendingLongName ?: defaultName).removePrefix("./").removePrefix("/")
                val name = stripLeading(rawEntryName, stripComponents)
                pendingLongName = null

                val mode = readOctal(header, 100, 8)
                val size = readOctal(header, 124, 12)
                val typeFlag = header[156].toInt().toChar()
                val linkName = pendingLongLink ?: readString(header, 157, 100)
                pendingLongLink = null

                // GNU LongName ('L') / LongLink ('K')
                if (typeFlag == 'L' || typeFlag == 'K') {
                    val data = ByteArray(size.toInt())
                    readFully(tar, data)
                    skipPadding(tar, size)
                    val value = String(data, Charsets.UTF_8).trimEnd('\u0000', '\n')
                    if (typeFlag == 'L') pendingLongName = value else pendingLongLink = value
                    continue
                }

                // PAX extended header ('x' / 'g') - skip payload
                if (typeFlag == 'x' || typeFlag == 'g') {
                    skipFully(tar, size)
                    skipPadding(tar, size)
                    continue
                }

                if (name.isEmpty()) {
                    skipFully(tar, size)
                    skipPadding(tar, size)
                    continue
                }

                val outFile = File(destDir, name)
                // Guard against path traversal outside rootfs
                if (!outFile.canonicalPath.startsWith(canonicalDest)) {
                    skipFully(tar, size)
                    skipPadding(tar, size)
                    continue
                }

                when (typeFlag) {
                    '5' -> {
                        outFile.mkdirs()
                    }
                    '2' -> {
                        // Symlink
                        outFile.parentFile?.mkdirs()
                        if (outFile.exists()) outFile.delete()
                        runCatching { Os.symlink(linkName, outFile.absolutePath) }
                    }
                    '1' -> {
                        // Hard link
                        outFile.parentFile?.mkdirs()
                        val targetRel = stripLeading(linkName.removePrefix("./").removePrefix("/"), stripComponents)
                        val target = File(destDir, targetRel)
                        if (outFile.exists()) outFile.delete()
                        runCatching { Os.link(target.absolutePath, outFile.absolutePath) }
                    }
                    '0', '\u0000' -> {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos ->
                            copyBytes(tar, fos, size)
                        }
                        if ((mode and 0x49L) != 0L) {
                            outFile.setExecutable(true, false)
                        }
                        outFile.setReadable(true, false)
                    }
                    else -> {
                        skipFully(tar, size)
                    }
                }

                skipPadding(tar, size)
                entries++
                if (entries % 80 == 0) onEntry(entries)
            }
        }
    }

    private fun readFully(input: InputStream, buffer: ByteArray): Boolean {
        var offset = 0
        while (offset < buffer.size) {
            val read = input.read(buffer, offset, buffer.size - offset)
            if (read < 0) return false
            offset += read
        }
        return true
    }

    private fun copyBytes(input: InputStream, output: FileOutputStream, count: Long) {
        val buf = ByteArray(16 * 1024)
        var remaining = count
        while (remaining > 0) {
            val toRead = minOf(remaining, buf.size.toLong()).toInt()
            val read = input.read(buf, 0, toRead)
            if (read < 0) break
            output.write(buf, 0, read)
            remaining -= read
        }
    }

    private fun skipFully(input: InputStream, count: Long) {
        var remaining = count
        val discard = ByteArray(8 * 1024)
        while (remaining > 0) {
            val toRead = minOf(remaining, discard.size.toLong()).toInt()
            val read = input.read(discard, 0, toRead)
            if (read < 0) break
            remaining -= read
        }
    }

    private fun skipPadding(input: InputStream, size: Long) {
        val rem = (size % BLOCK_SIZE).toInt()
        if (rem != 0) {
            skipFully(input, (BLOCK_SIZE - rem).toLong())
        }
    }

    private fun stripLeading(path: String, count: Int): String {
        if (count <= 0) return path
        val parts = path.split('/').filter { it.isNotEmpty() }
        if (parts.size <= count) return ""
        return parts.drop(count).joinToString("/")
    }

    private fun readString(buf: ByteArray, offset: Int, length: Int): String {
        var end = offset
        val limit = offset + length
        while (end < limit && buf[end] != 0.toByte()) end++
        return String(buf, offset, end - offset, Charsets.UTF_8).trim()
    }

    private fun readOctal(buf: ByteArray, offset: Int, length: Int): Long {
        val raw = readString(buf, offset, length).trim()
        if (raw.isEmpty()) return 0L
        return raw.toLongOrNull(8) ?: 0L
    }
}
