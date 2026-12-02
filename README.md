# Lester Launcher — TV Xiaomi (Google TV)

Launcher propio y liviano para un TV Xiaomi A Pro (MiTV-MOOR4, Android 11 / Google TV), más los scripts de diagnóstico, limpieza y respaldo usados para dejar el TV a punto.

![Inicio](docs/capturas/inicio-logos.png)

## Qué hace el launcher

- **Encabezado:** logo propio arriba a la izquierda (sobre franja translúcida), hora grande, fecha en español y clima de Viña del Mar (Open-Meteo, sin clave).
- **Franja de accesos:** estado de red (nombre del Wi-Fi / Ethernet), salvapantallas, ajustes del launcher, ajustes del TV y botones de las **entradas HDMI** conectadas (con su nombre personalizado; atenuadas si el equipo está en espera).
- **Apps en dos zonas:** principales (5 por fila) y "poco usadas" (8 por fila), sin destacados ni publicidad. Se ordenan con el control: mantener OK → *Mover* (al cruzar la línea cambian de zona) o *Pasar a…*. También *Ocultar* e *Información de la app*.
- **Estilos de tarjeta:** colores originales, Grafito, Azul acero, Violeta humo, minimalista solo texto, logos sobre fondo oscuro (la forma del logo en el color de la app) y logos grafito. La tarjeta enfocada recupera su color.
- **Fondos rotativos** con fundido (intervalo configurable) y pie con "Lester Fibla Saavedra | lesterfibla.com" al final de la lista.
- **Vuelve a la última entrada al encender:** si al apagar se estaba viendo una entrada HDMI, al encender el TV vuelve a ella (en Google TV lo hacía su launcher, que aquí está desactivado). Requiere `adb shell appops set cl.lester.launcher GET_USAGE_STATS allow`.
- Al volver al inicio pide el foco de audio, para que no siga sonando una entrada HDMI detrás.

## Estructura

```
launcher/                 Proyecto Android (Java, Gradle 8.7, AGP 8.5, minSdk 26)
assets/logos, fondos/     Logos y fondos que se copian al TV
respaldo_2026-11-29/      Estado original del TV y scripts
  estado_paquetes.csv     Estado de los 145 paquetes antes de tocar nada
  propuesta.md            Diagnóstico y propuesta de limpieza
  cambios_2026-11-29.log  Paquetes desactivados
  restore.ps1             Revierte todo (reactiva paquetes y launcher de Google)
  usar-lester-launcher.ps1   Deja Lester Launcher como inicio
  volver-a-google-tv.ps1     Vuelve al launcher de Google TV
docs/capturas/            Capturas del TV
```

Los APK de terceros, los ajustes y el diagnóstico del equipo quedan solo en el PC (ver `.gitignore`).

## Compilar e instalar

Requisitos: JDK 17, Android SDK (platform 34, build-tools 34) y `adb` en la misma red que el TV con depuración activada.

```powershell
cd launcher
.\gradlew.bat assembleRelease
adb connect <IP_DEL_TV>:5555
adb install -r app\build\outputs\apk\release\app-release.apk
```

Copiar logos y fondos:

```powershell
adb push assets\logos\1-logo-alt.png /sdcard/Android/data/cl.lester.launcher/files/logos/
adb push assets\fondos\. /sdcard/Android/data/cl.lester.launcher/files/fondos/
adb shell pm grant cl.lester.launcher android.permission.ACCESS_FINE_LOCATION   # nombre del Wi-Fi
```

Dejarlo como inicio: `respaldo_2026-11-29\usar-lester-launcher.ps1 -Ip <IP_DEL_TV>` (o define `$env:TV_IP`). Volver a Google TV: `volver-a-google-tv.ps1`.

> El APK release se firma con la clave de depuración del PC. Para actualizar desde otro equipo sin desinstalar, usa la misma clave (`%USERPROFILE%\.android\debug.keystore`).

## Limpieza aplicada (reversible)

Desactivados con `pm disable-user`: telemetría y estadísticas de Xiaomi, Mi TV+, pestaña/promos de Xiaomi, canales Xiaomi, contenido web Xiaomi, modo demo, Play Juegos, Feedback, impresión, TalkBack, música/galería/reproductor/explorador Xiaomi, actualizador de apps Xiaomi, TV Manager, PatchWall y, para usar este launcher, el launcher de Google TV y la recuperación del setup. Todo se revierte con `restore.ps1`.

## Archivos entre el PC y el TV

En `herramientas/` (doble clic):
- **Traer capturas del TV.bat:** copia las capturas nuevas del TV a `Imágenes\Capturas TV`.
- **Subir videos al TV.bat:** sube al TV (carpeta `Movies`) lo que pongas en `Vídeos\Para TV`.

La primera vez piden la IP del TV y la guardan en `herramientas/tv-ip.txt` (no se sube al repo). También se puede usar X-plore File Manager en el TV con su servidor WiFi (navegador, puerto 1111) o FTP (puerto 2222), agregado en Windows como ubicación de red.
