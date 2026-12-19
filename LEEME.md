# RetroEmu: emulador de NES, Super Nintendo, Nintendo 64 y Game Boy Advance para Android

## Cómo funciona
- **Biblioteca**: toca «Agregar ROM» y elige uno o varios archivos (`.nes .smc .sfc .n64 .z64 .v64 .gba .rom .zip`).
  La app detecta la consola por la extensión o, para `.rom`/`.bin`, leyendo la cabecera del archivo.
  Si no la reconoce, te pregunta de qué consola es.
- **Núcleos de emulación** (código abierto, de libretro). Se descargan solos la primera vez que juegas cada consola:
  | Consola | Núcleo |
  |---|---|
  | NES | FCEUmm |
  | Super Nintendo | Snes9x |
  | Nintendo 64 | Mupen64Plus-Next (requiere OpenGL ES 3) |
  | Game Boy Advance | mGBA (no necesita BIOS) |
- **En el juego**: controles táctiles según la consola, y también mandos Bluetooth/USB.
  El botón ☰ o el botón «atrás» abren el menú: guardar o cargar estado, reiniciar, salir.
  Las partidas que guarda el propio juego (SRAM) se conservan solas.
- Mantén pulsado un juego de la lista para eliminarlo o cambiarle la consola.

## Cómo compilarlo e instalarlo
1. Instala **Android Studio** (https://developer.android.com/studio).
2. *File → Open…* y elige la carpeta `RetroEmu`. Espera a que termine la sincronización de Gradle.
3. En el teléfono activa *Opciones de desarrollador → Depuración USB* y conéctalo por cable.
4. Pulsa ▶ *Run*. Para tener un APK que puedas pasar al teléfono:
   *Build → Build App Bundle(s) / APK(s) → Build APK(s)*.

## Notas
- Usa solo ROMs de juegos que tengas en propiedad (copias de tus propios cartuchos).
- Snes9x y otros núcleos tienen licencias de uso no comercial: no vendas esta app.
- N64 es la consola más exigente: en teléfonos de gama baja algunos juegos irán lentos.
