<#
  tv-archivos.ps1 - Intercambia archivos con el TV por la red (ADB).
    -Accion capturas : trae las capturas del TV a "Imágenes\Capturas TV" (y abre la carpeta)
    -Accion videos   : sube al TV (carpeta Movies) los videos de "Vídeos\Para TV"
  La IP se toma de -Ip, de $env:TV_IP o del archivo tv-ip.txt junto a este script.
#>
param(
  [ValidateSet("capturas", "videos")][string]$Accion = "capturas",
  [string]$Ip
)

$aqui = Split-Path -Parent $MyInvocation.MyCommand.Path
if (-not $Ip) { $Ip = $env:TV_IP }
$ipFile = Join-Path $aqui "tv-ip.txt"
if (-not $Ip -and (Test-Path $ipFile)) { $Ip = (Get-Content $ipFile -TotalCount 1).Trim() }
if (-not $Ip) {
  $Ip = Read-Host "IP del TV (Ajustes > Red del TV)"
  if ($Ip) { Set-Content -Path $ipFile -Value $Ip -Encoding ascii }
}
if (-not $Ip) { Write-Error "Sin IP del TV."; exit 1 }

$adb = (Get-Command adb -ErrorAction SilentlyContinue).Source
if (-not $adb) { $adb = "$env:LOCALAPPDATA\Microsoft\WinGet\Packages\Google.PlatformTools_Microsoft.Winget.Source_8wekyb3d8bbwe\platform-tools\adb.exe" }
$dev = "$($Ip):5555"

$con = & $adb connect $dev 2>&1 | Out-String
if ($con -notmatch "connected") {
  Write-Host "No pude conectar con el TV ($dev)." -ForegroundColor Red
  Write-Host "Revisa en el TV: Ajustes > Sistema > Opciones de desarrollador > Depuración por red (activada)."
  exit 1
}

if ($Accion -eq "capturas") {
  $dest = Join-Path ([Environment]::GetFolderPath("MyPictures")) "Capturas TV"
  New-Item -ItemType Directory -Force $dest | Out-Null
  $origenes = @("/sdcard/Pictures/Screenshots", "/sdcard/DCIM/Screenshots")
  $total = 0
  foreach ($o in $origenes) {
    $lista = & $adb -s $dev shell "ls $o 2>/dev/null" | Where-Object { $_ -match '\.(png|jpg|jpeg|webp)\s*$' }
    foreach ($f in $lista) {
      $f = $f.Trim()
      if (-not (Test-Path (Join-Path $dest $f))) { & $adb -s $dev pull "$o/$f" "$dest" | Out-Null; $total++ }
    }
  }
  Write-Host "Capturas nuevas copiadas: $total -> $dest" -ForegroundColor Green
  Start-Process explorer.exe $dest
}
else {
  $src = Join-Path ([Environment]::GetFolderPath("MyVideos")) "Para TV"
  New-Item -ItemType Directory -Force $src | Out-Null
  $videos = Get-ChildItem $src -File | Where-Object { $_.Extension -match '^\.(mp4|mkv|avi|mov|m4v|webm|ts)$' }
  if (-not $videos) {
    Write-Host "Pon tus videos en: $src y vuelve a ejecutar." -ForegroundColor Yellow
    Start-Process explorer.exe $src
    exit 0
  }
  foreach ($v in $videos) {
    Write-Host "Subiendo $($v.Name)..."
    & $adb -s $dev push "$($v.FullName)" "/sdcard/Movies/" | Out-Host
  }
  & $adb -s $dev shell "am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Movies" | Out-Null
  Write-Host "Listo. En el TV están en la carpeta Movies (ábrelos con MX Player o Kodi)." -ForegroundColor Green
}
