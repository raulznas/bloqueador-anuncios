# AdPass

> ⚠️ **En desarrollo.** La app todavía no está probada en móviles reales: puede fallar o no reconocer algunos anuncios. Úsala bajo tu responsabilidad.

App de Android para controlar los anuncios de los juegos, app por app.

## Modos

- **Sin tocar**: la app funciona normal.
- **Sin anuncios**: cuando el juego abre un anuncio, se tapa con una cortina negra, se silencia y se cierra solo.
- **Elegibles**: los anuncios intrusivos se tapan y se cierran, pero puedes ver los de recompensa:
  - Toca la burbuja 🎁 (o el ajuste rápido «Ficha») **antes** de pulsar el botón de recompensa del juego. El siguiente anuncio se deja ver.
  - Si un anuncio se tapa por error, pulsa «Dejar verlo» en la cortina.

La app no bloquea la descarga de anuncios: los deja cargar y actúa cuando se van a mostrar. Por eso no hace falta reiniciar el juego y las ofertas de revivir o duplicar siguen funcionando.

## Instalar

1. Ve a **Releases** en este repositorio y descarga el `.apk` más reciente desde el móvil.
2. Ábrelo e instálalo (Android pedirá permitir instalar desde esa app).
3. Abre **AdPass** → Inicio → «Activar el Portero» → Accesibilidad → AdPass → activar.
   - Si sale «ajuste restringido»: Información de la app → menú ⋮ → «Permitir ajustes restringidos».
4. Elige el modo de cada juego.
5. Opcional: añade el botón «Ficha» a los ajustes rápidos.

Las versiones nuevas se instalan encima sin perder los ajustes. Desde la propia app, «Buscar actualizaciones» descarga e instala la última versión (la primera vez pide permiso para instalar apps).

Si Play Protect bloquea la primera instalación: Play Store → tu foto → Play Protect → ⚙️ → desactivar «Analizar apps con Play Protect», instalar, y volver a activarlo.

## Registro

En «Ver registro de anuncios» se apunta cada anuncio detectado (red, pantalla, qué se decidió). Sirve para ajustar la app a cada juego.
