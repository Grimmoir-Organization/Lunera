import org.grimmoir.lunera.core.updater.ApkPatch
import java.io.File
import java.security.MessageDigest

/** Run the actual updater implementation against two locally signed release files. */
fun main(args: Array<String>) {
    val (old, target, delta) = args.map(::File)
    val digest = MessageDigest.getInstance("SHA-256")
    target.inputStream().use { stream ->
        val buf = ByteArray(65536)
        while (true) {
            val n = stream.read(buf)
            if (n == -1) break
            digest.update(buf, 0, n)
        }
    }
    val hash = digest.digest().joinToString("") { "%02x".format(it) }
    val output = File.createTempFile("lunera-check", ".apk")
    try {
        delta.inputStream().use { ApkPatch.apply(old, it, output, target.length(), hash) }
        check(java.nio.file.Files.mismatch(output.toPath(), target.toPath()) == -1L)
        if (args.size == 4) output.copyTo(File(args[3]))
        println("Reconstructed signed APK matches byte for byte: $hash")
    } finally {
        output.delete()
    }
}
