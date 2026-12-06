# Uso:
#   Local: .\scripts\evidencias-seguridad.ps1
#   Nube:  .\scripts\evidencias-seguridad.ps1 -base "https://<servicio>.onrender.com" -claveDemo "<NEXO_CLAVE_DEMO>"
# La clave de la nube no se escribe en el repositorio: se pasa al ejecutar.
param(
    [string]$base = "http://localhost:8080",
    [string]$claveDemo = "Nexo2026!"
)

function Codigo([scriptblock]$bloque) {
    try { & $bloque | Out-Null; return "200" }
    catch { return [string][int]$_.Exception.Response.StatusCode }
}

Write-Host "--- M5: comunicación con $base ---"
if ($base.StartsWith("https://")) {
    "Petición a /salud por HTTPS (esperado 200)          -> " + (Codigo { Invoke-RestMethod "$base/salud" })
} else {
    "Aviso: $base no usa HTTPS. Solo se acepta en desarrollo local."
}

function Login($usuario, $clave = $claveDemo) {
    Invoke-RestMethod -Uri "$base/api/auth/login" -Method Post -ContentType "application/json" `
        -Body (@{ usuario = $usuario; clave = $clave } | ConvertTo-Json)
}

$cmi = (Login "admin.cmi").token
$hosp = (Login "admin.hospital").token
$hCmi = @{ Authorization = "Bearer $cmi" }
$hHosp = @{ Authorization = "Bearer $hosp" }

Write-Host "--- M3: autenticación y autorización ---"
"Sin token a /api/referencias (esperado 401)        -> " + (Codigo { Invoke-RestMethod "$base/api/referencias" })
"Token del hospital a /api/referencias (esperado 200) -> " + (Codigo { Invoke-RestMethod "$base/api/referencias" -Headers $hHosp })
"Token del CMI a /api/referencias (esperado 403)     -> " + (Codigo { Invoke-RestMethod "$base/api/referencias" -Headers $hCmi })
"Token del hospital enviando (esperado 403)          -> " + (Codigo { Invoke-RestMethod "$base/api/referencias" -Method Post -Headers $hHosp -ContentType "application/json" -Body "{}" })
"CMI revocando de otro origen (esperado 403)         -> " + (Codigo { Invoke-RestMethod "$base/api/autorizaciones/revocar" -Method Post -Headers $hCmi -ContentType "application/json" -Body '{"origen":"Otro CMI","idAutorizacionOrigen":1}' })
"Token falso (esperado 401)                          -> " + (Codigo { Invoke-RestMethod "$base/api/referencias" -Headers @{ Authorization = "Bearer esto.no.es.un.token" } })

Write-Host "--- M4: validación ---"
"Login con inyección SQL (esperado 401)              -> " + (Codigo { Login "admin.cmi' OR '1'='1" "x" })
"Cuerpo que no es JSON (esperado 400)                -> " + (Codigo { Invoke-RestMethod "$base/api/auth/login" -Method Post -ContentType "application/json" -Body "no es json" })

Write-Host "--- M1: bloqueo del login (usa un usuario de prueba, no bloquea cuentas reales) ---"
1..5 | ForEach-Object { Codigo { Login "usuario.prueba" "mala" } | Out-Null }
"Sexto intento con el mismo usuario (esperado 429)   -> " + (Codigo { Login "usuario.prueba" "mala" })

Write-Host "--- M1: cierre de sesión ---"
"Cerrar sesión del hospital (esperado 200)           -> " + (Codigo { Invoke-RestMethod "$base/api/auth/logout" -Method Post -Headers $hHosp })
"Token del hospital tras cerrar (esperado 401)       -> " + (Codigo { Invoke-RestMethod "$base/api/referencias" -Headers $hHosp })