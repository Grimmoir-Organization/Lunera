package org.grimmoir.lunera.core.updater

import java.io.*
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream
import org.junit.Assert.*
import org.junit.Test

class ApkPatchTest {
    private fun hash(data: ByteArray) = MessageDigest.getInstance("SHA-256").digest(data)
    private val base = "abcdef".toByteArray()
    private val target = "cde12ab".toByteArray()
    private val digest = hash(target).joinToString("") { "%02x".format(it) }

    private fun patch(offset: Long): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(GZIPOutputStream(bytes)).use {
            it.writeInt(0x4c504331)
            it.writeLong(7)
            it.write(hash(base))
            it.writeLong(offset)
            it.writeLong(3)
            it.writeLong(-1)
            it.writeLong(2)
            it.writeBytes("12")
            it.writeLong(0)
            it.writeLong(2)
        }
        return bytes.toByteArray()
    }

    @Test fun reconstructOrReject() {
        val source = File.createTempFile("source", ".apk")
        val output = File.createTempFile("candidate", ".apk")
        try {
            source.writeBytes(base)
            ApkPatch.apply(source, patch(2).inputStream(), output, 7, digest)
            assertArrayEquals(target, output.readBytes())
            for (offset in listOf(1L, 5L, Long.MAX_VALUE, -2L)) {
                assertTrue(runCatching { ApkPatch.apply(source, patch(offset).inputStream(), output, 7, digest) }.isFailure)
                assertFalse(output.exists())
            }
            source.writeBytes(target)
            assertTrue(runCatching { ApkPatch.apply(source, patch(2).inputStream(), output, 7, digest) }.isFailure)
            assertArrayEquals(target, source.readBytes())
        } finally {
            source.delete()
            output.delete()
        }
    }
}
