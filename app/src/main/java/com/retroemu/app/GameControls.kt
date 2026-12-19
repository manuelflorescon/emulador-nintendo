package com.retroemu.app

import android.view.KeyEvent
import com.swordfish.libretrodroid.GLRetroView

/** Controles en pantalla de cada consola. [onMenu] abre el menú del juego. */
fun gameControls(console: Console, retroView: GLRetroView, onMenu: () -> Unit): List<Control> {
    fun key(code: Int) = { down: Boolean ->
        retroView.sendKeyEvent(if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, code)
    }

    val dpad = Control.Dpad(0.13f, 0.64f, 0.19f) { x, y ->
        retroView.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD, x, y)
    }
    val menu = Control.Button("☰", 0.5f, 0.07f, 0.05f) { down -> if (down) onMenu() }
    val select = Control.Button("SELECT", 0.42f, 0.91f, 0.06f, key(KeyEvent.KEYCODE_BUTTON_SELECT))
    val start = Control.Button("START", 0.58f, 0.91f, 0.06f, key(KeyEvent.KEYCODE_BUTTON_START))
    val l = Control.Button("L", 0.07f, 0.14f, 0.08f, key(KeyEvent.KEYCODE_BUTTON_L1))
    val r = Control.Button("R", 0.93f, 0.14f, 0.08f, key(KeyEvent.KEYCODE_BUTTON_R1))

    return when (console) {
        Console.NES -> listOf(
            dpad, select, start, menu,
            Control.Button("B", 0.78f, 0.72f, 0.09f, key(KeyEvent.KEYCODE_BUTTON_B)),
            Control.Button("A", 0.91f, 0.60f, 0.09f, key(KeyEvent.KEYCODE_BUTTON_A)),
        )
        Console.GBA -> listOf(
            dpad, select, start, menu, l, r,
            Control.Button("B", 0.78f, 0.72f, 0.09f, key(KeyEvent.KEYCODE_BUTTON_B)),
            Control.Button("A", 0.91f, 0.60f, 0.09f, key(KeyEvent.KEYCODE_BUTTON_A)),
        )
        Console.SNES -> listOf(
            dpad, select, start, menu, l, r,
            Control.Button("X", 0.85f, 0.46f, 0.075f, key(KeyEvent.KEYCODE_BUTTON_X)),
            Control.Button("Y", 0.77f, 0.62f, 0.075f, key(KeyEvent.KEYCODE_BUTTON_Y)),
            Control.Button("A", 0.93f, 0.62f, 0.075f, key(KeyEvent.KEYCODE_BUTTON_A)),
            Control.Button("B", 0.85f, 0.78f, 0.075f, key(KeyEvent.KEYCODE_BUTTON_B)),
        )
        Console.N64 -> {
            // Botones C = palanca analógica derecha del RetroPad (configuración por defecto de Mupen64Plus-Next)
            fun c(x: Float, y: Float) = { down: Boolean ->
                retroView.sendMotionEvent(
                    GLRetroView.MOTION_SOURCE_ANALOG_RIGHT, if (down) x else 0f, if (down) y else 0f,
                )
            }
            listOf(
                Control.Stick(0.13f, 0.62f, 0.17f) { x, y ->
                    retroView.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT, x, y)
                },
                Control.Button("Z", 0.07f, 0.40f, 0.075f, key(KeyEvent.KEYCODE_BUTTON_L2)),
                l, r, menu,
                Control.Button("START", 0.5f, 0.91f, 0.065f, key(KeyEvent.KEYCODE_BUTTON_START)),
                // En Mupen64Plus-Next: A del N64 = B del RetroPad, B del N64 = Y del RetroPad
                Control.Button("A", 0.79f, 0.76f, 0.085f, key(KeyEvent.KEYCODE_BUTTON_B)),
                Control.Button("B", 0.70f, 0.60f, 0.085f, key(KeyEvent.KEYCODE_BUTTON_Y)),
                Control.Button("C↑", 0.90f, 0.38f, 0.06f, c(0f, -1f)),
                Control.Button("C↓", 0.90f, 0.64f, 0.06f, c(0f, 1f)),
                Control.Button("C←", 0.84f, 0.51f, 0.06f, c(-1f, 0f)),
                Control.Button("C→", 0.96f, 0.51f, 0.06f, c(1f, 0f)),
            )
        }
    }
}
