package com.retroemu.app

import android.content.Context
import android.os.Build
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * Descarga (una sola vez) los núcleos de emulación libretro de código abierto
 * desde el buildbot oficial de libretro y los guarda en el almacenamiento privado.
 *
 *  - NES:  FCEUmm
 *  - SNES: Snes9x
 *  - N64:  Mupen64Plus-Next (GLES3)
 *  - GBA:  mGBA
 */
class CoreManager(private val context: Context) {

    /** ABI del proceso actual: el núcleo debe coincidir con ella para poder cargarse. */
    private val abi: String = run {
        val candidates = if (Process.is64Bit()) Build.SUPPORTED_64_BIT_ABIS else Build.SUPPORTED_32_BIT_ABIS
        candidates.firstOrNull { it in SUPPORTED_ABIS } ?: "arm64-v8a"
    }

    private val coresDir = File(context.filesDir, "cores/$abi").apply { mkdirs() }

    fun coreFile(console: Console) = File(coresDir, "${console.coreName}_libretro_android.so")

    fun isInstalled(console: Console) = coreFile(console).let { it.isFile && it.length() > 0 }

    /** Descarga el núcleo si falta. [onProgress] recibe 0..100 (o -1 si el tamaño es desconocido). */
    suspend fun ensureCore(console: Console, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val target = coreFile(console)
        if (isInstalled(console)) return@withContext target

        val url = URL("$BUILDBOT/$abi/${console.coreName}_libretro_android.so.zip")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
        try {
            if (conn.responseCode != 200) error("No se pudo descargar el núcleo (HTTP ${conn.responseCode})")
            val total = conn.contentLengthLong
            val tmp = File(coresDir, target.name + ".part")
            ZipInputStream(CountingStream(conn.inputStream) { read ->
                onProgress(if (total > 0) (read * 100 / total).toInt() else -1)
            }).use { zip ->
                var entry = zip.nextEntry
                while (entry != null && !entry.name.endsWith(".so")) entry = zip.nextEntry
                entry ?: error("El archivo descargado no contiene un núcleo .so")
                tmp.outputStream().use { zip.copyTo(it) }
            }
            if (!tmp.renameTo(target)) error("No se pudo guardar el núcleo")
            // Android 14+ exige que el código cargado dinámicamente sea de solo lectura.
            target.setReadOnly()
            target
        } finally {
            conn.disconnect()
        }
    }

    private class CountingStream(
        private val inner: java.io.InputStream,
        private val onRead: (Long) -> Unit,
    ) : java.io.FilterInputStream(inner) {
        private var count = 0L
        private var lastReport = 0L
        override fun read(): Int = super.read().also { if (it >= 0) add(1) }
        override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { if (it > 0) add(it.toLong()) }
        private fun add(n: Long) {
            count += n
            if (count - lastReport > 64 * 1024) { lastReport = count; onRead(count) }
        }
    }

    companion object {
        private const val BUILDBOT = "https://buildbot.libretro.com/nightly/android/latest"
        private val SUPPORTED_ABIS = setOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
    }
}
