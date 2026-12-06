# Despliegue del servidor en la nube (RNF24, RNF10, M5)

Entorno de prueba en **Render** (plan gratuito, HTTPS incluido). Alternativa: Railway, con
el mismo `servidor/Dockerfile`.

## Qué hay en el repositorio

| Archivo | Para qué |
|---|---|
| `servidor/Dockerfile` | Compila el JAR con el `gradlew` del proyecto (`buildFatJar`) y lo ejecuta en una imagen solo con JRE 21, con un usuario sin privilegios |
| `servidor/.dockerignore` | Deja fuera `build/`, `data/` y las carpetas del IDE |
| `servidor/src/main/resources/application.yaml` | `port: "$PORT:8080"`: en la nube usa el puerto que asigna la plataforma; en local, 8080 |

El JAR que genera `buildFatJar` se llama `servidor-all.jar` (comprobado en local).

## Pasos en Render

1. Entrar a Render con la cuenta de GitHub del grupo y crear un **Web Service** desde el
   repositorio `NexoSalud`.
2. **Root Directory:** `servidor`. **Runtime:** Docker. **Plan:** Free.
3. **Environment** (nunca en el repositorio):
   - `NEXO_JWT_SECRET`: una frase larga (32 caracteres o más), distinta de la local.
     En PowerShell: `[Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Max 256 }))`
   - `NEXO_CLAVE_DEMO`: una clave nueva (8 o más caracteres), para no usar `Nexo2026!` en internet.
4. Desplegar y abrir `https://<servicio>.onrender.com/salud` en el navegador: debe responder
   con el candado de HTTPS. Captura para `evidencias/`.
5. En la app, Inicio del CMI: guardar `https://<servicio>.onrender.com` y **Probar conexión**.
6. Evidencias de seguridad contra la nube:

   ```powershell
   .\scripts\evidencias-seguridad.ps1 -base "https://<servicio>.onrender.com" -claveDemo "<NEXO_CLAVE_DEMO>"
   ```

## La app: solo HTTPS fuera de debug

- `app/src/main/res/xml/network_security_config.xml`: `cleartextTrafficPermitted="false"`.
- `app/src/debug/res/xml/network_security_config.xml`: lo reemplaza en debug y permite HTTP
  para el servidor local (`10.0.2.2` o la IP de la laptop).
- `ReferenciaRepository.normalizarDireccion`: en release rechaza `http://` con el mensaje
  "Use una dirección https://" (prueba `rechazaHttpEnReleaseYLoAceptaEnDebug`).

## Limitaciones del plan gratuito (hay que decirlas)

- El servicio se duerme tras unos minutos sin uso y la primera petición tarda varios
  segundos. La app espera 5 s para conectar y 10 s por petición, que puede no alcanzar:
  **antes de la demostración, abrir `/salud` en el navegador**.
- El disco no es permanente: la base SQLite se borra en cada despliegue o reinicio.
  Para el piloto se acepta; en producción haría falta una base administrada (PostgreSQL)
  o un disco persistente.
- Al borrarse la base del servidor, los ids de la app pueden chocar con los nuevos
  (limitación conocida de los ids locales, decisión D6).

## Decisiones

- **Sin certificado propio en local:** exigiría instalar la autoridad en el emulador y en
  cada teléfono. En la nube el certificado lo emite una autoridad reconocida por Android.
- **Sin certificate pinning:** la plataforma renueva el certificado sola; fijarlo rompería
  la app en cada renovación. Queda declarado en la matriz OWASP (M5).
