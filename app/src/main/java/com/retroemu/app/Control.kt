package com.retroemu.app

/**
 * Control táctil en pantalla, con multitáctil.
 * Las posiciones son fracciones del ancho/alto de la pantalla (0..1) y el radio
 * es una fracción del lado más corto, así se adapta a cualquier teléfono.
 */
sealed class Control(val fx: Float, val fy: Float, val fr: Float) {
    /** Botón normal. */
    class Button(val label: String, fx: Float, fy: Float, fr: Float, val onChange: (Boolean) -> Unit) :
        Control(fx, fy, fr)

    /** Cruceta de 8 direcciones: envía x, y en {-1, 0, 1}. */
    class Dpad(fx: Float, fy: Float, fr: Float, val onChange: (Float, Float) -> Unit) : Control(fx, fy, fr)

    /** Palanca analógica: envía x, y en [-1, 1]. */
    class Stick(fx: Float, fy: Float, fr: Float, val onChange: (Float, Float) -> Unit) : Control(fx, fy, fr)
}
