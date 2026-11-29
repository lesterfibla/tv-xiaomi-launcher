<#
  usar-lester-launcher.ps1 - Deja Lester Launcher como pantalla de inicio del TV.
  Desactiva el launcher de Google TV y la pantalla de recuperación del setup (ambos
  tienen prioridad sobre launchers de terceros) y fija Lester Launcher como inicio.
  Se revierte con volver-a-google-tv.ps1 o restore.ps1.

  Uso: .\usar-lester-launcher.ps1 -Ip <IP_DEL_TV>   (o define $env:TV_IP)
#>
param([string]$Ip = $env:TV_IP)
if (-not $Ip) { Write-Error "Indica la IP del TV con -Ip <IP_DEL_TV> o con la variable TV_IP"; exit 1 }

$adb = (Get-Command adb -ErrorAction SilentlyContinue).Source
if (-not $adb) { $adb = "$env:LOCALAPPDATA\Microsoft\WinGet\Packages\Google.PlatformTools_Microsoft.Winget.Source_8wekyb3d8bbwe\platform-tools\adb.exe" }
$dev = "$($Ip):5555"

& $adb connect $dev | Out-Host
& $adb -s $dev shell "pm disable-user --user 0 com.google.android.apps.tv.launcherx" | Out-Host
& $adb -s $dev shell "pm disable-user --user 0 com.google.android.tungsten.setupwraith" | Out-Host
& $adb -s $dev shell "cmd package set-home-activity --user 0 cl.lester.launcher/.MainActivity" | Out-Host
& $adb -s $dev shell "input keyevent KEYCODE_HOME" | Out-Host
