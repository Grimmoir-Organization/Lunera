package org.grimmoir.lunera.core.updater

import java.io.*
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/** Streaming copy/literal format. The signed APK is reconstructed in a separate file. */
object ApkPatch {
    private const val LIMIT = 512L * 1024 * 1024

    fun apply(base: File, patch: InputStream, output: File, size: Long, sha256: String,
              progress: (Long) -> Unit = {}) {
        require(size in 1..LIMIT && sha256.matches(Regex("[0-9a-f]{64}")))
        require(output.canonicalFile != base.canonicalFile)
        val buffer = ByteArray(65536)
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            DataInputStream(GZIPInputStream(patch, buffer.size)).use { input ->
                require(input.readInt() == 0x4c504331 && input.readLong() == size)
                val baseHash = ByteArray(32).also { input.readFully(it) }
                base.inputStream().use { source ->
                    while (true) {
                        val n = source.read(buffer)
                        if (n < 0) break
                        digest.update(buffer, 0, n)
                    }
                }
                require(digest.digest().contentEquals(baseHash))
                var written = 0L
                var operations = 0
                RandomAccessFile(base, "r").use { source ->
                    output.outputStream().buffered().use { sink ->
                        while (written < size) {
                            require(++operations <= 100000)
                            val offset = input.readLong()
                            var left = input.readLong()
                            require(left in 1..(size - written))
                            if (offset != -1L) {
                                require(offset >= 0 && offset <= source.length() - left)
                                source.seek(offset)
                            }
                            while (left > 0) {
                                val n = minOf(buffer.size.toLong(), left).toInt()
                                if (offset == -1L) input.readFully(buffer, 0, n)
                                else source.readFully(buffer, 0, n)
                                sink.write(buffer, 0, n)
                                digest.update(buffer, 0, n)
                                written += n
                                left -= n
                                progress(written)
                            }
                        }
                        require(input.read() == -1)
                    }
                }
                require(digest.digest().joinToString("") { "%02x".format(it) } == sha256)
            }
        } catch (failure: Exception) {
            output.delete()
            throw failure
        }
    }
}
