<#
  volver-a-google-tv.ps1 - Vuelve a dejar el launcher de Google TV como pantalla de inicio.
  Reactiva com.google.android.apps.tv.launcherx y com.google.android.tungsten.setupwraith
  (desactivados el 2026-11-29 para usar Lester Launcher) y fija Google TV como inicio.
  Lester Launcher queda instalado; se puede seguir abriendo desde la lista de apps.

  Uso: .\volver-a-google-tv.ps1 -Ip <IP_DEL_TV>   (o define $env:TV_IP)
#>
param([string]$Ip = $env:TV_IP)
if (-not $Ip) { Write-Error "Indica la IP del TV con -Ip <IP_DEL_TV> o con la variable TV_IP"; exit 1 }

$adb = (Get-Command adb -ErrorAction SilentlyContinue).Source
if (-not $adb) { $adb = "$env:LOCALAPPDATA\Microsoft\WinGet\Packages\Google.PlatformTools_Microsoft.Winget.Source_8wekyb3d8bbwe\platform-tools\adb.exe" }
$dev = "$($Ip):5555"

& $adb connect $dev | Out-Host
& $adb -s $dev shell "pm enable --user 0 com.google.android.tungsten.setupwraith" | Out-Host
& $adb -s $dev shell "pm enable --user 0 com.google.android.apps.tv.launcherx" | Out-Host
& $adb -s $dev shell "cmd package set-home-activity --user 0 com.google.android.apps.tv.launcherx/.home.HomeActivity" | Out-Host
& $adb -s $dev shell "input keyevent KEYCODE_HOME" | Out-Host
Write-Host "Listo. Si algo no aparece, reinicia el TV: adb -s $dev reboot"
