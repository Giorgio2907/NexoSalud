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

| Proyecto | Cantidad |
|---|---|
| App, locales | 194 |
| App, instrumentadas | 28 |
| Servidor | 103 |
| **Total** | **325** |

Orden de ejecución: primero las locales de la app (generan `contrato/*.json`), luego
las del servidor (`cd servidor` y `.\gradlew.bat test`). Las instrumentadas necesitan el emulador
y van al final: desinstalan la app y se pierden sus datos.

Tras borrar los datos de la app, los ids locales vuelven a 1 y el servidor puede responder 409
("mismo identificador y datos distintos") o 403 (una autorización con ese id ya fue revocada).
En desarrollo: detener el servidor, borrar `servidor/data/nexo_servidor.db` y reiniciarlo.

## Evidencias de seguridad

Ver `docs/MATRIZ_OWASP.md`. Con el servidor encendido, `scripts/evidencias-seguridad.ps1`
ejecuta las pruebas de acceso. Las capturas van en `evidencias/`.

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

## Requerimientos cubiertos (Sprints 2 a 4)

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
| RF11 | Registrar cada acceso: quién, cuándo, paciente y resultado | App: `AuditoriaRepository` (login, envío, pertinencia, autorización, revocación, confirmación). Servidor: `AuditoriaRepositorio` (login, envío, lectura del resumen, revocación, contrarreferencia y accesos fuera del perfil) |
| RF12 | Consultar y filtrar la auditoría | Pestaña Auditoría con filtros por día, usuario, paciente y resultado. El CMI ve su registro local; el hospital, `GET /api/auditoria` |
| RF13 | El hospital registra y envía la contrarreferencia | Detalle de la referencia recibida; `POST /api/referencias/{id}/contrarreferencia`; estado CONTRARREFERIDA |
| RF14 | El CMI confirma la recepción | `ContrarreferenciaRepository`: descarga en paralelo con `supervisorScope` y confirmación con `@Update`; estado CERRADA en ambos lados |

## Conteo de pruebas

| Proyecto | Clase | Pruebas |
|---|---|---|
| App (local) | ReferenciaRepositoryTest | 34 |
| | AutorizacionRepositoryTest | 29 |
| | KtorServidorApiTest | 23 |
| | ReglasAutorizacionTest | 12 |
| | ResumenRepositoryTest | 12 |
| | PacienteRepositoryTest | 11 |
| | PaqueteFhirTest | 11 |
| | RecibidasRepositoryTest | 11 |
| | ContrarreferenciaRepositoryTest | 10 |
| | AuditoriaTest | 8 |
| | AuthRepositoryTest | 6 |
| | SesionServidorRepositoryTest | 6 |
| | HashClaveTest | 5 |
| | LectorPaqueteFhirTest | 5 |
| | DatosInicialesTest | 4 |
| | PertinenciaTest | 4 |
| | AlmacenTokenTest | 3 |
| | **Subtotal** | **194** |
| App (instrumentada) | AppDatabaseTest (26) y MigracionTest (2) | **28** |
| Servidor | ReferenciasApiTest | 23 |
| | AutenticacionApiTest | 15 |
| | ContrarreferenciaApiTest | 12 |
| | ReferenciaServicioTest | 12 |
| | ValidadorPaqueteFhirTest | 7 |
| | AuditoriaApiTest | 6 |
| | LimitadorIntentosTest | 5 |
| | ServicioTokenTest | 5 |
| | ValidacionApiTest | 5 |
| | HashClaveTest | 4 |
| | ReglasAutorizacionTest | 4 |
| | ListaNegraTokensTest | 2 |
| | TablasSprint4Test | 2 |
| | FlujoCompletoTest | 1 |
| | **Subtotal** | **103** |
| **Total** | | **325** |

## Matriz de seguridad (estilo OWASP Mobile Top 10)

| Control | Estado | Evidencia |
|---|---|---|
| M1 Credenciales | Token JWT solo en memoria, 30 minutos, revocable al cerrar sesión. Claves con PBKDF2 | Device Explorer sin `shared_prefs`; Database Inspector sin token |
| M2 Cadena de suministro | `libs.versions.toml` como inventario y Dependabot configurado | `.github/dependabot.yml` |
| M3 AuthN/AuthZ | Login, roles CMI y HOSPITAL en el servidor, origen tomado del token (anti-IDOR) | 401 sin token; 403 por rol; pruebas `AutenticacionApiTest` |
| M4 Validación | Validación en la app y en el servidor; consultas parametrizadas | Pruebas del servicio y de la API |
| M5 Comunicaciones | **Abierto: sin TLS** | — |
| M6 Privacidad | Código anonimizado, consentimiento explícito y registro de cada acceso permitido o denegado (RF11) | Patient del paquete sin nombre ni DNI; pestaña Auditoría; `AuditoriaApiTest` |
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
- Falta el panel comparativo (RF15) y la carga de datos reales anonimizados (RF17): Sprint 5.
- Los ids de referencias y autorizaciones son los de la base local del CMI. Si esa base se
  borra, chocan con los que ya tiene el servidor. La solución definitiva es identificarlos con un UUID.
- Para registrar la contrarreferencia, el hospital abre el detalle, y eso exige una autorización
  vigente: si el CMI revoca antes, el hospital ya no puede contrarreferir desde la app.
- La auditoría de la app y la del servidor son registros separados: el CMI ve el suyo y el
  hospital el del servidor. Tampoco se registran los fallos de conexión, solo las decisiones de acceso.
- La duplicidad de referencias se controla por paciente, hospital y especialidad mientras la
  referencia no esté CERRADA, en la app y en el servidor.
- Se usa HTTP sin cifrar, solo en compilaciones debug.
