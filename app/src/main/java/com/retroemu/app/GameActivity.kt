package com.retroemu.app

import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

/**
 * Pantalla de juego: el núcleo libretro dibuja en un GLRetroView (OpenGL ES)
 * y encima va el mando táctil adaptado a cada consola.
 */
class GameActivity : AppCompatActivity() {

    private lateinit var retroView: GLRetroView
    private lateinit var rom: Rom
    private lateinit var library: RomLibrary
    private var ready = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideSystemBars()

        val romPath = requireNotNull(intent.getStringExtra(EXTRA_ROM_PATH))
        val console = Console.valueOf(requireNotNull(intent.getStringExtra(EXTRA_CONSOLE)))
        val corePath = requireNotNull(intent.getStringExtra(EXTRA_CORE_PATH))
        library = RomLibrary(this)
        rom = Rom(File(romPath), console)

        val saveFile = library.saveFile(rom)
        val data = GLRetroViewData(this).apply {
            coreFilePath = corePath
            gameFilePath = romPath
            systemDirectory = File(filesDir, "system").apply { mkdirs() }.absolutePath
            savesDirectory = File(filesDir, "saves").apply { mkdirs() }.absolutePath
            saveRAMState = if (saveFile.isFile) saveFile.readBytes() else null
            rumbleEventsEnabled = false
            preferLowLatencyAudio = true
        }

        retroView = GLRetroView(this, data).apply {
            isFocusable = true
            isFocusableInTouchMode = true
        }
        lifecycle.addObserver(retroView)

        val root = FrameLayout(this)
        root.addView(retroView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER))
        root.addView(GamepadView(this, gameControls(console, retroView, ::showMenu)), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        setContentView(root)
        retroView.requestFocus()

        lifecycleScope.launch {
            retroView.getGLRetroEvents().filterIsInstance<GLRetroView.GLRetroEvents.FrameRendered>().first()
            ready = true
        }
        lifecycleScope.launch {
            retroView.getGLRetroErrors().collect { code -> showError(code) }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = showMenu()
        })
    }

    override fun onPause() {
        saveSram()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    // ---------- Menú: estados guardados, reinicio, salida ----------

    private fun showMenu() {
        val stateFile = library.stateFile(rom)
        val options = arrayOf("Continuar", "Guardar estado", "Cargar estado", "Reiniciar juego", "Salir")
        AlertDialog.Builder(this)
            .setTitle(rom.title)
            .setItems(options) { _, which ->
                when (which) {
                    1 -> runWhenReady {
                        stateFile.writeBytes(retroView.serializeState())
                        toast("Estado guardado")
                    }
                    2 -> runWhenReady {
                        if (!stateFile.isFile) toast("Aún no hay un estado guardado")
                        else if (retroView.unserializeState(stateFile.readBytes())) toast("Estado cargado")
                        else toast("No se pudo cargar el estado")
                    }
                    3 -> runWhenReady { retroView.reset() }
                    4 -> finish()
                }
            }
            .show()
    }

    private fun runWhenReady(block: () -> Unit) {
        if (!ready) { toast("El juego todavía está cargando"); return }
        runCatching(block).onFailure { toast("Error: ${it.message}") }
    }

    /** Guarda la memoria de la cartucho (partidas guardadas del propio juego). */
    private fun saveSram() {
        if (!ready) return
        runCatching {
            val sram = retroView.serializeSRAM()
            if (sram.isNotEmpty()) library.saveFile(rom).writeBytes(sram)
        }
    }

    private fun showError(code: Int) {
        val msg = when (code) {
            GLRetroView.ERROR_LOAD_LIBRARY -> "No se pudo cargar el núcleo de emulación."
            GLRetroView.ERROR_LOAD_GAME -> "No se pudo abrir la ROM. ¿Está dañada o es de otra consola?"
            GLRetroView.ERROR_GL_NOT_COMPATIBLE -> "Tu teléfono no es compatible con los gráficos que pide este núcleo (OpenGL ES 3)."
            else -> "Error del emulador (código $code)."
        }
        AlertDialog.Builder(this)
            .setTitle("Error")
            .setMessage(msg)
            .setCancelable(false)
            .setPositiveButton("Volver") { _, _ -> finish() }
            .show()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    companion object {
        const val EXTRA_ROM_PATH = "rom_path"
        const val EXTRA_CONSOLE = "console"
        const val EXTRA_CORE_PATH = "core_path"
    }
}
