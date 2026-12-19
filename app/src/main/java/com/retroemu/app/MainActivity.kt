package com.retroemu.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var library: RomLibrary
    private lateinit var cores: CoreManager
    private lateinit var listView: ListView
    private lateinit var emptyText: TextView
    private var roms: List<Rom> = emptyList()

    private val pickRoms = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) importRoms(uris)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        library = RomLibrary(this)
        cores = CoreManager(this)
        listView = findViewById(R.id.romList)
        emptyText = findViewById(R.id.emptyText)

        // Se aceptan todos los tipos: Android no conoce el MIME de .smc, .gba, .rom, etc.
        findViewById<Button>(R.id.addRomButton).setOnClickListener { pickRoms.launch(arrayOf("*/*")) }

        listView.setOnItemClickListener { _, _, pos, _ -> launch(roms[pos]) }
        listView.setOnItemLongClickListener { _, _, pos, _ -> confirmDelete(roms[pos]); true }
        refresh()
    }

    private fun refresh() {
        roms = library.list()
        // Cada fila: título del juego + consola
        listView.adapter = object : ArrayAdapter<Rom>(this, android.R.layout.simple_list_item_2, android.R.id.text1, roms) {
            override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
                val v = super.getView(position, convertView, parent)
                val rom = roms[position]
                v.findViewById<TextView>(android.R.id.text1).text = rom.title
                v.findViewById<TextView>(android.R.id.text2).text =
                    rom.console?.displayName ?: "Consola desconocida (toca para elegir)"
                return v
            }
        }
        emptyText.visibility = if (roms.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun importRoms(uris: List<Uri>) {
        lifecycleScope.launch {
            var failed = 0
            withContext(Dispatchers.IO) {
                for (uri in uris) runCatching { library.import(uri) }.onFailure { failed++ }
            }
            if (failed > 0) toast("No se pudieron importar $failed archivo(s)")
            refresh()
        }
    }

    private fun launch(rom: Rom) {
        val console = rom.console
        if (console == null) {
            askConsole(rom.file)
            return
        }
        if (cores.isInstalled(console)) {
            startGame(rom, console)
            return
        }
        // Primera vez con esta consola: descargar su núcleo.
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        val label = TextView(this).apply { text = "Descargando el núcleo de ${console.displayName}…" }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 32, 48, 0)
            addView(label); addView(bar)
        }
        val dialog = AlertDialog.Builder(this).setView(box).setCancelable(false).show()
        lifecycleScope.launch {
            val result = runCatching {
                cores.ensureCore(console) { p ->
                    runOnUiThread { bar.isIndeterminate = p < 0; if (p >= 0) bar.progress = p }
                }
            }
            dialog.dismiss()
            result.onSuccess { startGame(rom, console) }
                .onFailure { toast("Error al descargar: ${it.message}. Revisa tu conexión a internet.") }
        }
    }

    private fun startGame(rom: Rom, console: Console) {
        startActivity(
            Intent(this, GameActivity::class.java)
                .putExtra(GameActivity.EXTRA_ROM_PATH, rom.file.absolutePath)
                .putExtra(GameActivity.EXTRA_CONSOLE, console.name)
                .putExtra(GameActivity.EXTRA_CORE_PATH, cores.coreFile(console).absolutePath),
        )
    }

    private fun askConsole(file: File) {
        val consoles = Console.values()
        AlertDialog.Builder(this)
            .setTitle("¿De qué consola es «${file.name}»?")
            .setItems(consoles.map { it.displayName }.toTypedArray()) { _, which ->
                library.setConsole(file, consoles[which])
                refresh()
                launch(Rom(file, consoles[which]))
            }
            .show()
    }

    private fun confirmDelete(rom: Rom) {
        AlertDialog.Builder(this)
            .setTitle("Eliminar «${rom.title}»")
            .setMessage("Se borrarán la ROM importada, su partida guardada y su estado guardado de esta app.")
            .setPositiveButton("Eliminar") { _, _ -> library.delete(rom); refresh() }
            .setNeutralButton("Cambiar consola") { _, _ -> askConsole(rom.file) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
