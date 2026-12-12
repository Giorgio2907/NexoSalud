# Túnel del emulador al servidor Ktor de la laptop (solo desarrollo).
# Con el túnel, la app del emulador usa http://127.0.0.1:8080 en vez de http://10.0.2.2:8080:
# adb redirige el puerto 8080 del emulador al 8080 de la laptop, sin pasar por el router
# emulado (NAT) de Android. Dura mientras el emulador esté encendido.
#
#   .\scripts\tunel-adb.ps1           abre el túnel   (adb reverse tcp:8080 tcp:8080)
#   .\scripts\tunel-adb.ps1 -quitar   lo quita        (adb reverse --remove tcp:8080)
#   .\scripts\tunel-adb.ps1 -puerto 8081
param(
    [switch]$quitar,
    [int]$puerto = 8080
)

$adb = (Get-Command adb -ErrorAction SilentlyContinue).Source
if (-not $adb) {
    $adb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
}
if (-not (Test-Path $adb)) {
    Write-Host "No se encontró adb. Agregue Android\Sdk\platform-tools al PATH." -ForegroundColor Red
    exit 1
}

$equipos = & $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match "\tdevice$" }
if (-not $equipos) {
    Write-Host "No hay un emulador o teléfono conectado: ábralo y vuelva a ejecutar." -ForegroundColor Yellow
    exit 1
}

if ($quitar) {
    & $adb reverse --remove "tcp:$puerto"
    if ($LASTEXITCODE -eq 0) { Write-Host "Túnel tcp:$puerto quitado." }
} else {
    & $adb reverse "tcp:$puerto" "tcp:$puerto"
    if ($LASTEXITCODE -eq 0) {
        Write-Host "Túnel listo: en la app use http://127.0.0.1:$puerto" -ForegroundColor Green
    }
}
& $adb reverse --list
exit $LASTEXITCODE
