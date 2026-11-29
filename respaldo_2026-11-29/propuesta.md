# Diagnóstico y propuesta de limpieza (NO aplicada) — TV Xiaomi MiTV-MOOR4, 2026-11-29

## Diagnóstico
- **RAM**: 1,79 GB total. Usada ~1,63 GB, disponible ~0,8 GB (incluye caché). Swap ZRAM 360 de 600 MB en uso. Equipo con poca RAM: cada proceso residente cuenta.
- **Procesos con más RAM**: Netflix 156 MB (residente aunque no se use), system 132, Google Play Services 120, Ajustes 118, launcher Google TV 86 (+36 coreservices), Play Store 65, Mi Live TV 51, Asistente (katniss) 51, SystemUI 41, Chromecast 32, Teclado 23, **Xiaomi updateservice 23**, **Xiaomi analytics 16**, Quick settings Xiaomi 10.
- **CPU**: carga media ~58 (alta). El mayor consumidor es **logd con 64% de un núcleo**: el kernel/drivers MediaTek escriben log sin parar (el búfer del kernel registra ~860 millones de líneas en 9 días de encendido). Sin root no se puede silenciar; reiniciar el TV de vez en cuando ayuda a liberar memoria.
- **Almacenamiento**: /data 12 GB, usados 3,5 GB, libres 8,0 GB (68% libre). Sistema (solo lectura) 93–100%, normal. Apps 2,66 GB, datos 1,0 GB, **caché 0,46 GB**.
- **Mayores en disco**: Play Services 397 MB, launcher Google TV 369 MB (162 MB de caché), Play Store 274 MB (90 MB caché), Google TTS 250 MB, Disney+ 242 MB, Max 179 MB, MX Player 173 MB, Xiaomi tvhome.atv 151 MB.
- **Paquetes**: 145 (128 sistema, 16 usuario). 0 deshabilitados. `com.xiaomi.floatingframe` ya estaba desinstalado para el usuario.
- **Launcher actual**: Google TV (`com.google.android.apps.tv.launcherx`). Alternativas registradas: solo FallbackHome y la recuperación del setup.

## Propuesta: desactivar (`pm disable-user --user 0`, reversible con restore.ps1)
| Paquete | Qué es | Riesgo | Ahorro aprox. |
|---|---|---|---|
| com.miui.tv.analytics | Telemetría Xiaomi | Bajo | 16 MB RAM, menos actividad de fondo |
| com.xiaomi.statistic | Estadísticas Xiaomi | Bajo | fondo |
| com.mitv.tvhome.oemtab | Pestaña/promos Xiaomi en el launcher | Bajo | 81 MB disco |
| com.mitv.tvhome.mitvplus | Mi TV+ (canales FAST con publicidad) | Bajo | 58 MB disco |
| com.mitv.tvhome.michannel | Filas de canales Xiaomi | Bajo | — |
| com.xm.webcontent | Contenido web/promos Xiaomi | Bajo | — |
| fusion.android.tv.demo | Modo demo de tienda | Bajo | — |
| com.google.android.play.games | Play Juegos | Bajo | — |
| com.google.android.feedback | Envío de feedback Google | Bajo | — |
| com.android.printspooler | Impresión | Bajo | — |
| com.google.android.marvin.talkback | Lector de pantalla (si no lo usas) | Bajo | — |
| com.xiaomi.mimusic2 | Reproductor de música Xiaomi | Bajo | — |
| com.google.android.apps.tv.dreamx | Modo ambiente de Google (queda el salvapantallas básico) | Bajo | 40 MB disco |
| com.xiaomi.mitv.updateservice | Actualizador de apps Xiaomi (las OTA del sistema siguen por com.mitv.upgrader) | Medio | 23 MB RAM |
| com.mitv.gallery, com.mitv.videoplayer, com.xiaomi.mitv.mediaexplorer | Galería/reproductor USB Xiaomi (tienes MX Player y Kodi) | Medio | — |

**Ahorro estimado**: 40–60 MB de RAM fija, menos procesos y red de fondo, y ~200–300 MB de datos/caché en /data. El espacio de las APK de sistema **no** se libera (están en la partición de solo lectura). Aparte, borrar caché del launcher, Play Store y Disney+ libera ~300 MB sin desactivar nada.

## No tocar
| Paquete | Por qué |
|---|---|
| com.google.android.gms, gsf, com.android.vending | Base de Google: cuentas, Play Store, Cast, todo depende de ellos |
| com.google.android.apps.tv.launcherx | Launcher actual; sin otro instalado, el TV se queda sin pantalla de inicio |
| com.google.android.tungsten.setupwraith, partnersetup | Setup/recuperación del launcher |
| com.google.android.katniss, tv.assistant, tv.remote.service | Búsqueda por voz, Asistente, app de control remoto |
| com.google.android.apps.mediashell | Chromecast integrado |
| com.google.android.webview, inputmethod.latin, tts | WebView, teclado, voz: los usan muchas apps |
| com.google.android.videos | El launcher Google TV lo usa para catálogo/compras |
| com.mitv.livetv, com.mediatek.*, mitv.service, xiaomi.tvservice, dtv | Entradas HDMI, sintonizador, imagen y sonido |
| com.mi.bluetooth, com.android.bluetooth | Control remoto Bluetooth |
| com.xiaomi.gtv.settings, com.android.tv.settings, com.xiaomi.tvqs.overseas | Ajustes y panel rápido del botón del control |
| com.dolby.android.audio.service | Audio Dolby |
| com.mitv.upgrader, com.mitv.ABUpdateStatus | Actualizaciones de sistema (parches de seguridad) |
| com.mitv.tvhome.atv | Servicios Xiaomi del home; con dudas, mejor no tocarlo |
| providers.*, permissioncontroller, packageinstaller, systemui, android | Núcleo de Android |
| com.netflix.ninja, com.amazon.amazonvideo.livingroom, com.google.android.youtube.tvmusic | Las usas (confirmado 2026-11-29) |
| mediatek.factorymenu.ui | Menú de servicio, inofensivo y útil para recuperación |
