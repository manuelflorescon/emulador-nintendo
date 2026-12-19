package com.retroemu.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.util.zip.ZipInputStream

data class Rom(val file: File, val console: Console?) {
    val title: String get() = file.nameWithoutExtension
}

/**
 * Guarda las ROMs importadas dentro del almacenamiento privado de la app
 * (los núcleos libretro necesitan una ruta de archivo real).
 */
class RomLibrary(private val context: Context) {

    private val romsDir = File(context.filesDir, "roms").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("rom_consoles", Context.MODE_PRIVATE)

    fun list(): List<Rom> =
        (romsDir.listFiles() ?: emptyArray())
            .filter { it.isFile }
            .sortedBy { it.name.lowercase() }
            .map { Rom(it, consoleFor(it)) }

    fun consoleFor(file: File): Console? =
        prefs.getString(file.name, null)?.let { runCatching { Console.valueOf(it) }.getOrNull() }
            ?: Console.detect(file)

    /** Para archivos que no se pudieron identificar (p. ej. un .rom sin cabecera reconocible). */
    fun setConsole(file: File, console: Console) {
        prefs.edit().putString(file.name, console.name).apply()
    }

    fun delete(rom: Rom) {
        rom.file.delete()
        prefs.edit().remove(rom.file.name).apply()
        saveFile(rom).delete()
        stateFile(rom).delete()
    }

    /** Copia el archivo elegido por el usuario. Si es .zip extrae la ROM que contiene. */
    fun import(uri: Uri): File {
        val name = displayName(uri) ?: "rom_${System.currentTimeMillis()}.rom"
        val resolver = context.contentResolver

        if (name.lowercase().endsWith(".zip")) {
            resolver.openInputStream(uri).use { input ->
                ZipInputStream(requireNotNull(input)).use { zip ->
                    var best: File? = null
                    var entry = zip.nextEntry
                    while (entry != null) {
                        val entryName = File(entry.name).name
                        if (!entry.isDirectory && entryName.isNotBlank()) {
                            val out = File(romsDir, sanitize(entryName))
                            out.outputStream().use { zip.copyTo(it) }
                            // Nos quedamos con el primer archivo con extensión conocida
                            // (o el más grande si ninguna lo es).
                            val current = best
                            val known = isKnown(out)
                            if (current == null) {
                                best = out
                            } else {
                                val currentKnown = isKnown(current)
                                if ((known && !currentKnown) ||
                                    (known == currentKnown && out.length() > current.length())
                                ) {
                                    current.delete()
                                    best = out
                                } else {
                                    out.delete()
                                }
                            }
                        }
                        entry = zip.nextEntry
                    }
                    return best ?: error("El .zip no contiene ningún archivo")
                }
            }
        }

        val out = File(romsDir, sanitize(name))
        resolver.openInputStream(uri).use { input ->
            out.outputStream().use { requireNotNull(input).copyTo(it) }
        }
        return out
    }

    fun saveFile(rom: Rom) = File(File(context.filesDir, "saves").apply { mkdirs() }, rom.file.name + ".srm")
    fun stateFile(rom: Rom) = File(File(context.filesDir, "states").apply { mkdirs() }, rom.file.name + ".state")

    private fun displayName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    private fun isKnown(f: File) = f.extension.lowercase() in Console.allExtensions

    private fun sanitize(name: String) = name.replace(Regex("[/\\\\:*?\"<>|]"), "_")
}
