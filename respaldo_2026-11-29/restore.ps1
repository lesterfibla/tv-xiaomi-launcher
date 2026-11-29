<#
  restore.ps1 - Revierte desactivaciones/desinstalaciones futuras en el TV Xiaomi
  usando como referencia el estado guardado el 2026-11-29 (paquetes\estado_paquetes.csv).

  Que hace:
   1. Cada paquete que estaba HABILITADO en el respaldo:
        - si ahora falta para el usuario 0  -> cmd package install-existing <pkg>
        - si ahora esta deshabilitado        -> pm enable --user 0 <pkg>
   2. Restaura el launcher por defecto (Google TV launcherx).
   3. Con -ReinstalarApps: reinstala desde apks\ las apps de usuario que falten.
  No toca los ajustes (settings); estan en ajustes\ solo como referencia.

  Uso (PowerShell, desde esta carpeta):
     .\restore.ps1                       # usa $env:TV_IP
     .\restore.ps1 -Ip <IP_DEL_TV> -ReinstalarApps
     .\restore.ps1 -Simular              # solo muestra lo que haria
#>
param(
  [string]$Ip = $env:TV_IP,
  [switch]$ReinstalarApps,
  [switch]$Simular
)
if (-not $Ip) { Write-Error "Indica la IP del TV con -Ip <IP_DEL_TV> o con la variable TV_IP"; exit 1 }

$ErrorActionPreference = "Continue"
$aqui = Split-Path -Parent $MyInvocation.MyCommand.Path
$adb = (Get-Command adb -ErrorAction SilentlyContinue).Source
if (-not $adb) { $adb = "$env:LOCALAPPDATA\Microsoft\WinGet\Packages\Google.PlatformTools_Microsoft.Winget.Source_8wekyb3d8bbwe\platform-tools\adb.exe" }
$dev = "$($Ip):5555"

& $adb connect $dev | Out-Host
function Invoke-TvShell([string]$c) { & $adb -s $dev shell $c }
function Invoke-Paso([string]$c) {
  if ($Simular) { Write-Host "[simular] $c" } else { Write-Host "> $c"; Invoke-TvShell $c | Out-Host }
}

$ref = Import-Csv (Join-Path $aqui "paquetes\estado_paquetes.csv")
$instalados   = @(Invoke-TvShell "pm list packages"    | ForEach-Object { $_.Trim() -replace '^package:','' })
$deshabilitados = @(Invoke-TvShell "pm list packages -d" | ForEach-Object { $_.Trim() -replace '^package:','' })

$cambios = 0
foreach ($p in $ref | Where-Object { $_.estado -eq 'habilitado' }) {
  $pkg = $p.paquete
  if ($instalados -notcontains $pkg) {
    if ($p.tipo -eq 'sistema') { Invoke-Paso "cmd package install-existing $pkg"; $cambios++ }
    elseif ($ReinstalarApps) {
      $apks = Get-ChildItem (Join-Path $aqui "apks\$pkg") -Filter *.apk -ErrorAction SilentlyContinue
      if ($apks) {
        if ($Simular) { Write-Host "[simular] adb install-multiple $pkg ($($apks.Count) apk)" }
        else { & $adb -s $dev install-multiple -r @($apks.FullName) | Out-Host }
        $cambios++
      } else { Write-Warning "No hay APK respaldado de $pkg" }
    } else { Write-Warning "$pkg (app de usuario) falta. Usa -ReinstalarApps o reinstala desde Play Store." }
  }
  elseif ($deshabilitados -contains $pkg) { Invoke-Paso "pm enable --user 0 $pkg"; $cambios++ }
}

# Launcher por defecto
Invoke-Paso "cmd package set-home-activity com.google.android.apps.tv.launcherx/.home.HomeActivity"

Write-Host "`nListo. Paquetes restaurados: $cambios. Reinicia el TV si algo no aparece: adb -s $dev reboot"
