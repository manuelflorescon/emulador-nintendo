package com.retroemu.app

import java.io.File
import java.io.RandomAccessFile

/**
 * Consolas soportadas y el núcleo libretro que emula cada una.
 * [coreName] es el nombre del núcleo en el buildbot de libretro.
 */
enum class Console(
    val displayName: String,
    val coreName: String,
    val extensions: Set<String>,
) {
    NES("Nintendo (NES)", "fceumm", setOf("nes", "fds", "unf", "unif")),
    SNES("Super Nintendo", "snes9x", setOf("smc", "sfc", "swc", "fig", "bs")),
    N64("Nintendo 64", "mupen64plus_next_gles3", setOf("n64", "z64", "v64")),
    GBA("Game Boy Advance", "mgba", setOf("gba", "agb"));

    companion object {
        val allExtensions: Set<String> = values().flatMap { it.extensions }.toSet()

        /**
         * Identifica la consola de un archivo. Primero por extensión y, si la extensión
         * es genérica (.rom, .bin…), leyendo la cabecera del archivo.
         * Devuelve null si no se pudo determinar.
         */
        fun detect(file: File): Console? {
            val ext = file.extension.lowercase()
            values().firstOrNull { ext in it.extensions }?.let { return it }
            return detectByHeader(file)
        }

        private fun detectByHeader(file: File): Console? {
            if (!file.isFile || file.length() < 16) return null
            RandomAccessFile(file, "r").use { raf ->
                val head = ByteArray(0xC0)
                raf.readFully(head, 0, minOf(head.size.toLong(), raf.length()).toInt())

                // NES (iNES / NES 2.0): "NES" + 0x1A
                if (head[0] == 'N'.code.toByte() && head[1] == 'E'.code.toByte() &&
                    head[2] == 'S'.code.toByte() && head[3] == 0x1A.toByte()
                ) return NES

                // N64: big-endian (.z64), byte-swapped (.v64) o little-endian (.n64)
                val magic = ((head[0].toInt() and 0xFF) shl 24) or ((head[1].toInt() and 0xFF) shl 16) or
                    ((head[2].toInt() and 0xFF) shl 8) or (head[3].toInt() and 0xFF)
                if (magic == 0x80371240.toInt() || magic == 0x37804012 || magic == 0x40123780) return N64

                // GBA: byte fijo 0x96 en 0xB2 + inicio del logo de Nintendo en 0x04
                if (raf.length() >= 0xC0 && (head[0xB2].toInt() and 0xFF) == 0x96 &&
                    (head[4].toInt() and 0xFF) == 0x24 && (head[5].toInt() and 0xFF) == 0xFF
                ) return GBA

                // SNES: buscar checksum + complemento válidos en las cabeceras LoROM/HiROM,
                // con o sin la cabecera de copiadora de 512 bytes.
                val copier = if (raf.length() % 1024 == 512L) 512L else 0L
                for (base in longArrayOf(0x7FC0, 0xFFC0, 0x40FFC0)) {
                    val off = base + copier
                    if (raf.length() < off + 0x20) continue
                    val hdr = ByteArray(0x20)
                    raf.seek(off)
                    raf.readFully(hdr)
                    val complement = (hdr[0x1C].toInt() and 0xFF) or ((hdr[0x1D].toInt() and 0xFF) shl 8)
                    val checksum = (hdr[0x1E].toInt() and 0xFF) or ((hdr[0x1F].toInt() and 0xFF) shl 8)
                    if ((complement xor checksum) == 0xFFFF) return SNES
                }
            }
            return null
        }
    }
}
