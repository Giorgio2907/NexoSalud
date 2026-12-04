# NEXO SALUD

Piloto de interoperabilidad clínica entre el CMI El Progreso y el Hospital Nacional
Sergio E. Bernales (DIRIS Lima Norte). App Android (Kotlin, Compose, Room, Hilt) y
servidor Ktor.

## Estructura

| Carpeta | Contenido |
|---|---|
| `app/` | App Android: UI, ViewModels, Room, cliente Ktor |
| `servidor/` | Servidor Ktor del hospital (proyecto aparte, se abre en IntelliJ con JDK 21) |
| `contrato/` | `paquete-ejemplo.json` y `solicitud-ejemplo.json`: los genera la app y los valida el servidor |

## Cómo ejecutarlo

1. **Servidor:** abrir `servidor/` en IntelliJ y ejecutar `.\gradlew.bat run`
   (o `iniciar_servidor.bat`). Escucha en el puerto 8080.
2. **App:** abrir la raíz en Android Studio y ejecutar el módulo `app`.
3. En la pestaña Inicio del CMI, configurar la dirección del hospital y pulsar
   **Probar conexión**:
   - Emulador: `http://10.0.2.2:8080`. Si no conecta (pasa en algunas versiones del
     emulador), ejecutar `adb reverse tcp:8080 tcp:8080` y usar `http://127.0.0.1:8080`.
     El `adb reverse` se repite cada vez que se reinicia el emulador.
   - Teléfono: la IP de la laptop, por ejemplo `http://192.168.1.10:8080`, en la misma red
     y con Java permitido en el firewall de Windows.

El hospital usa la misma dirección guardada para su establecimiento.

## Cuentas de demostración

| Usuario | Clave | Establecimiento |
|---|---|---|
| `admin.cmi` | `Nexo2026!` | CMI El Progreso |
| `admin.hospital` | `Nexo2026!` | Hospital Bernales |

Son solo para desarrollo.

## Pruebas

1. Primero las de la app (generan `contrato/paquete-ejemplo.json`):
   en Android Studio, clic derecho en `test` y en `androidTest` > Run.
   Las instrumentadas desinstalan la app al terminar: se pierden los datos del emulador.
2. Después las del servidor: `cd servidor` y `.\gradlew.bat test`.

Si cambia `PaqueteFhir`, correr ambas y hacer commit del JSON actualizado.

En desarrollo, si se borran los datos de la app, los ids de las referencias vuelven a 1
y el servidor responde 409 (idempotencia). Borrar `servidor/data/nexo_servidor.db`
y reiniciar el servidor.

## Seguridad del servidor

El servidor autentica con JWT (vida de 30 minutos) y comprueba el rol en cada ruta.

Variables de entorno (opcionales en desarrollo):

| Variable | Para qué sirve |
|---|---|
| `NEXO_JWT_SECRET` | Secreto de firma del token (32 caracteres o más). Si falta, se genera uno aleatorio y los tokens dejan de valer al reiniciar |
| `NEXO_CLAVE_DEMO` | Clave de las cuentas de demostración del servidor (8 o más caracteres). Si falta, `Nexo2026!` |
| `NEXO_TOKEN_MINUTOS` | Vida del token en minutos (1 a 1440). Por defecto, 30 |

Las cuentas `admin.cmi` y `admin.hospital` existen también en el servidor.
Nunca suba un secreto real al repositorio.

## Requerimientos cubiertos (Sprints 2 y 3)

| RF | Qué pide | Dónde está |
|---|---|---|
| RF01 | Iniciar sesión con permisos por establecimiento | `AuthRepository`, `HashClave` (PBKDF2), navegación por perfil; en el servidor, JWT y roles |
| RF03 | Resumen clínico con CIE-10 obligatorio | `ResumenRepository`, `NuevoResumenScreen`; el servidor también exige CIE-10 |
| RF04 | Alerta de pertinencia | `Pertinencia`, diálogo "¿Mantener la referencia?" |
| RF05 | Registrar la referencia | `ReferenciaRepository`, `NuevaReferenciaScreen` |
| RF06 | Enviar la referencia con el resumen FHIR | `PaqueteFhir`, `KtorServidorApi`, servidor Ktor (subconjunto FHIR) |
| RF07 | El hospital consulta el resumen sin volver a registrarlo | `RecibidasRepository`, `LectorPaqueteFhir`, pantallas de Recibidas |
| RF08 | Registrar la autorización (hospital y duración) | `AutorizacionRepository.registrar`, `NuevaAutorizacionScreen`, consentimiento explícito |
| RF09 | Consultar, revocar y vencer automáticamente | `revocar`, `vencerCaducadas` (al abrir la app y el detalle), aviso al servidor y reintento |
| RF10 | Validar la autorización antes de enviar o mostrar | App: `ReferenciaRepository.enviar`. Servidor: 403 al recibir y al consultar, sin entregar el paquete |

## Conteo de pruebas

| Proyecto | Clase | Pruebas |
|---|---|---|
| App (local) | AutorizacionRepositoryTest | 27 |
| | ReferenciaRepositoryTest | 29 |
| | KtorServidorApiTest | 20 |
| | ReglasAutorizacionTest | 12 |
| | ResumenRepositoryTest | 12 |
| | PaqueteFhirTest | 11 |
| | PacienteRepositoryTest | 10 |
| | RecibidasRepositoryTest | 7 |
| | AuthRepositoryTest | 6 |
| | SesionServidorRepositoryTest | 6 |
| | HashClaveTest | 5 |
| | LectorPaqueteFhirTest | 5 |
| | DatosInicialesTest | 4 |
| | PertinenciaTest | 4 |
| | AlmacenTokenTest | 3 |
| | **Subtotal** | **161** |
| App (instrumentada) | AppDatabaseTest (21) y MigracionTest (1) | **22** |
| Servidor | ReferenciasApiTest | 23 |
| | AutenticacionApiTest | 15 |
| | ReferenciaServicioTest | 12 |
| | ValidadorPaqueteFhirTest | 7 |
| | LimitadorIntentosTest | 5 |
| | ServicioTokenTest | 5 |
| | HashClaveTest | 4 |
| | ReglasAutorizacionTest | 4 |
| | ListaNegraTokensTest | 2 |
| | **Subtotal** | **77** |
| **Total** | | **260** |

## Matriz de seguridad (estilo OWASP Mobile Top 10)

| Control | Estado | Evidencia |
|---|---|---|
| M1 Credenciales | Token JWT solo en memoria, 30 minutos, revocable al cerrar sesión. Claves con PBKDF2 | Device Explorer sin `shared_prefs`; Database Inspector sin token |
| M2 Cadena de suministro | `libs.versions.toml` como inventario y Dependabot configurado | `.github/dependabot.yml` |
| M3 AuthN/AuthZ | Login, roles CMI y HOSPITAL en el servidor, origen tomado del token (anti-IDOR) | 401 sin token; 403 por rol; pruebas `AutenticacionApiTest` |
| M4 Validación | Validación en la app y en el servidor; consultas parametrizadas | Pruebas del servicio y de la API |
| M5 Comunicaciones | **Abierto: sin TLS** | — |
| M6 Privacidad | Código anonimizado y consentimiento explícito | Patient del paquete sin nombre ni DNI |
| M8 Configuración | `allowBackup="false"`; HTTP solo en debug | `AndroidManifest.xml` |
| M9 Almacenamiento | Token fuera del almacenamiento; la base no está cifrada | Database Inspector |
| M10 Criptografía | PBKDF2, SHA-256 y HMAC-SHA256; sin MD5 | `clave_hash` con formato `pbkdf2:...` |

## Limitaciones conocidas

- El catálogo CIE-10 es una muestra de 30 códigos; las marcas de "no pertinente"
  y la lista de especialidades son de ejemplo.
- El paquete FHIR es un subconjunto inspirado en la guía del MINSA, sin declarar
  sus perfiles: identifica al paciente con un código anonimizado y no incluye
  Profesional.
- Sin TLS: la clave y el token viajan en claro. Es lo primero a resolver antes de un uso real.
- Sin MFA ni refresh tokens. Con el token vencido hay que cerrar sesión y volver a ingresar.
- La lista negra de tokens y el bloqueo de intentos viven en memoria: se pierden al
  reiniciar el servidor.
- La clave de demostración está en el código (se puede sobrescribir con `NEXO_CLAVE_DEMO`).
- Si se revoca una autorización con el servidor apagado, el hospital puede seguir viendo
  el resumen hasta que se le avise o la autorización venza.
- El aviso de Inicio muestra si hay sesión con el servidor (token vigente), no si el
  servidor responde en ese momento.
- El consentimiento es una declaración del personal: no se captura firma del paciente.
- Las denegaciones todavía no se registran (auditoría, RF11, Sprint 4).
- Falta la contrarreferencia (estados CONTRARREFERIDA y CERRADA) y el panel.
- Se usa HTTP sin cifrar, solo en compilaciones debug.
