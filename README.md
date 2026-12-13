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
| `datos/` | `validacion-ejemplo.csv`: datos **simulados** para probar la carga de validación (RF17) |
| `docs/` | Matriz OWASP, inventarios de datos y dependencias, despliegue en la nube |
| `scripts/` | `tunel-adb.ps1` (túnel del emulador) y `evidencias-seguridad.ps1` (pruebas de acceso) |
| `iniciar_servidor.bat` | Abre el túnel y levanta el servidor local |
| `BACKLOG.md` | Reparto de módulos por integrante, historias del MVP (RF01–RF17) y pendientes futuros |

El reparto de módulos acordado por el equipo, los criterios de entrega del MVP y las dependencias o pendientes técnicos se detallan en [BACKLOG.md](BACKLOG.md).

## Cómo ejecutarlo

### Con el servidor en la nube (compilación release)

La release solo acepta direcciones `https://`. El servidor está desplegado en Render
(ver `docs/DESPLIEGUE_NUBE.md`):

- URL: `https://nexosalud.onrender.com` (desplegado el 12/12/2026).
- **El plan gratuito se duerme** tras unos minutos sin uso: la primera petición puede tardar
  cerca de un minuto. Antes de una demostración, abrir `https://nexosalud.onrender.com/salud`
  en el navegador y esperar la respuesta.
- La base del servidor en la nube es efímera: se borra en cada despliegue o reinicio.

En Inicio del CMI, guardar esa dirección y pulsar **Probar conexión**.

### En local (compilación debug)

1. **Emulador:** abrirlo primero (Device Manager de Android Studio).
2. **Servidor:** doble clic en `iniciar_servidor.bat`. Abre el túnel `adb reverse` y levanta
   el servidor en el puerto 8080 (o en `PORT`, si está definida). También se puede abrir
   `servidor/` en IntelliJ y ejecutar `.\gradlew.bat run`, pero entonces el túnel se abre a
   mano (paso 4).
3. **App:** abrir la raíz en Android Studio y ejecutar el módulo `app`.
4. En la pestaña Inicio del CMI, la dirección del hospital ya viene como
   `http://127.0.0.1:8080`: pulsar **Probar conexión**.

#### El túnel `adb reverse` (emulador)

El emulador vive en una red propia, detrás de un router emulado que hace NAT: desde ahí,
`127.0.0.1` es el propio emulador y la laptop solo se alcanza por la IP especial `10.0.2.2`.
En desarrollo, `adb reverse` une los dos puertos directamente: el 8080 del emulador pasa a
ser el 8080 de la laptop, y la app usa `http://127.0.0.1:8080` como si el servidor estuviera
en el teléfono.

```powershell
.\scripts\tunel-adb.ps1            # adb reverse tcp:8080 tcp:8080
.\scripts\tunel-adb.ps1 -quitar    # adb reverse --remove tcp:8080
```

El script busca `adb` en el PATH o en `%LOCALAPPDATA%\Android\Sdk\platform-tools`. El túnel
dura mientras el emulador esté encendido: si se reinicia, se vuelve a abrir. Sin túnel, la
dirección es `http://10.0.2.2:8080`.

- Teléfono por Wi-Fi: la IP de la laptop, por ejemplo `http://192.168.1.10:8080`, en la misma
  red y con Java permitido en el firewall de Windows. Por cable USB también sirve el túnel.

El hospital usa la misma dirección guardada para su establecimiento. Solo la compilación
debug acepta `http://`.

### Vencimiento en segundo plano (WorkManager, RF09)

Aplica la clase de la semana 15 (aplicaciones de segundo plano). Al abrir la app,
`NexoSaludApp` programa `VencimientoWorker` con `enqueueUniquePeriodicWork` cada 15 minutos
(el mínimo de WorkManager; Android puede demorarlo según la batería). Aun con la app cerrada,
las autorizaciones VIGENTES que pasaron su fecha de fin quedan VENCIDAS, y si venció alguna
se registra en la auditoría como **Vencimiento automático**, con usuario "Sistema".

| Pieza | Qué hace |
|---|---|
| `worker/VencimientoWorker.kt` | `CoroutineWorker`: `doWork` es `suspend` y llama a Room sin `runBlocking`. Las dependencias las pide a Hilt con un `@EntryPoint` (la misma base que el resto de la app) |
| `worker/SegundoPlano.kt` | Programa (`PeriodicWorkRequestBuilder`), ejecuta una vez (`OneTimeWorkRequestBuilder`) y cancela (`cancelUniqueWork`). Pasa el origen con `setInputData` y el worker devuelve cuántas venció en su `outputData` |
| `data/repository/VencimientoAutomatico.kt` | La lógica, aparte para probarla sin Android (`VencimientoAutomaticoTest`) |
| Tarjeta **Vencimiento en segundo plano** (Inicio del CMI) | Estado y próxima revisión (`getWorkInfosForUniqueWorkFlow`), **Revisar ahora**, **Detener** y **Activar** |

El worker no usa el token del servidor (vive solo en memoria, M1): no avisa revocaciones ni
descarga contrarreferencias en segundo plano. **Detener** dura hasta que se vuelve a abrir la
app, porque RF09 exige el vencimiento automático. Para verlo en el emulador:
`adb shell dumpsys jobscheduler | findstr VencimientoWorker`.

### Datos de validación (RF17)

En Inicio del CMI, la tarjeta **Datos de validación** abre un CSV con las columnas
`codigo_anonimizado;cie10;medicamentos;alergias;resultados` (columnas separadas por `;`
y varios valores en una celda por `|`). Se rechaza el archivo entero si trae columnas con
datos personales (nombre, apellidos, DNI, teléfono, dirección) y fila por fila si el CIE-10
no está en el catálogo, el código parece un DNI o faltan columnas; cada rechazo dice su línea
y su motivo. `datos/validacion-ejemplo.csv` es un ejemplo
**simulado**: 11 filas, 3 rechazadas a propósito.

### Panel comparativo (RF15)

Pestaña **Panel** del CMI. Compara la línea base (informe, octubre de 2019) con el último
corte guardado del piloto o, si no hay, con el cálculo en vivo. Exámenes repetidos, pasos y
tiempo de registro se ingresan a mano al guardar un corte. "Sin dato" nunca se trata como cero.
En el CMI, el catálogo CIE-10 se abre desde el botón de Inicio.

## Cuentas de demostración

| Usuario | Clave | Establecimiento |
|---|---|---|
| `admin.cmi` | `Nexo2026!` | CMI El Progreso |
| `admin.hospital` | `Nexo2026!` | Hospital Bernales |

Son solo para desarrollo.

## Pruebas

| Proyecto | Cantidad |
|---|---|
| App, locales | 233 |
| App, instrumentadas | 34 |
| Servidor | 103 |
| **Total** | **370** |

Orden de ejecución: primero las locales de la app (generan `contrato/*.json`), luego
las del servidor (`cd servidor` y `.\gradlew.bat test`). Las instrumentadas necesitan el emulador
y van al final: desinstalan la app y se pierden sus datos.

Tras borrar los datos de la app, los ids locales vuelven a 1 y el servidor puede responder 409
("mismo identificador y datos distintos") o 403 (una autorización con ese id ya fue revocada).
En desarrollo: detener el servidor, borrar `servidor/data/nexo_servidor.db` y reiniciarlo.

## Evidencias de seguridad

Ver `docs/MATRIZ_OWASP.md`. Con el servidor encendido, `scripts/evidencias-seguridad.ps1`
ejecuta las pruebas de acceso. Contra la nube:
`.\scripts\evidencias-seguridad.ps1 -base "https://nexosalud.onrender.com" -claveDemo "Nexo2026!"`.

Capturas en `evidencias/`:

| Archivo | Qué muestra |
|---|---|
| `m1-m3-m4-script-seguridad.png` | Script de seguridad contra el servidor local (Sprint 3) |
| `m1-clave-hash-pbkdf2.png` | Claves guardadas como `pbkdf2:...` en la tabla `usuario` |
| `m1-sin-shared-prefs.png` | La app no guarda el token en el teléfono |
| `s5-https-candado.png` | `/salud` en Render por HTTPS con certificado válido (M5, RNF24) |
| `s5-script-seguridad-nube.png` | El mismo script contra la nube: todos los códigos esperados |
| `s5-app-conectada-https.png` | La app con sesión iniciada contra `https://nexosalud.onrender.com` |
| `s5-carga-csv.png` | Carga del CSV de validación: 8 filas cargadas y 3 rechazadas (RF17) |
| `s5-contrarreferencia-recibida.png` | El CMI recibe las indicaciones del hospital (RF13) |
| `s5-recepcion-confirmada.png` | El CMI confirma y la referencia queda cerrada (RF14) |
| `s5-panel.png` | Panel comparativo de línea base y piloto (RF15) |
| `s5-segundo-plano.png` | Vencimiento de autorizaciones con WorkManager (RF09) |
| `s5-auditoria-servidor.png` | Auditoría del servidor vista por el hospital (RF11, RF12) |

La captura de la contrarreferencia se tomó antes de corregir la hora del servidor: su
"Enviada" sale con la hora UTC de Render (5 horas más). Corregido después: el servidor
usa la hora de Lima en todas sus fechas.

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

## Requerimientos cubiertos (RF01 a RF17)

| RF | Qué pide | Dónde está |
|---|---|---|
| RF01 | Iniciar sesión con permisos por establecimiento | `AuthRepository`, `HashClave` (PBKDF2), navegación por perfil; en el servidor, JWT y roles |
| RF02 | Registrar y consultar pacientes con código anonimizado | `PacienteRepository`, pantallas de Pacientes |
| RF03 | Resumen clínico con CIE-10 obligatorio | `ResumenRepository`, `NuevoResumenScreen`; el servidor también exige CIE-10 |
| RF04 | Alerta de pertinencia | `Pertinencia`, diálogo "¿Mantener la referencia?" |
| RF05 | Registrar la referencia | `ReferenciaRepository`, `NuevaReferenciaScreen` |
| RF06 | Enviar la referencia con el resumen FHIR | `PaqueteFhir`, `KtorServidorApi`, servidor Ktor (subconjunto FHIR) |
| RF07 | El hospital consulta el resumen sin volver a registrarlo | `RecibidasRepository`, `LectorPaqueteFhir`, pantallas de Recibidas |
| RF08 | Registrar la autorización (hospital y duración) | `AutorizacionRepository.registrar`, `NuevaAutorizacionScreen`, consentimiento explícito |
| RF09 | Consultar, revocar y vencer automáticamente | `revocar`; `vencerCaducadas` al abrir la app y el detalle, y cada 15 minutos en segundo plano con WorkManager (`VencimientoWorker`); aviso al servidor y reintento |
| RF10 | Validar la autorización antes de enviar o mostrar | App: `ReferenciaRepository.enviar`. Servidor: 403 al recibir y al consultar, sin entregar el paquete |
| RF11 | Registrar cada acceso: quién, cuándo, paciente y resultado | App: `AuditoriaRepository` (login, envío, pertinencia, autorización, revocación, confirmación). Servidor: `AuditoriaRepositorio` (login, envío, lectura del resumen, revocación, contrarreferencia y accesos fuera del perfil) |
| RF12 | Consultar y filtrar la auditoría | Pestaña Auditoría con filtros por día, usuario, paciente y resultado. El CMI ve su registro local; el hospital, `GET /api/auditoria` |
| RF13 | El hospital registra y envía la contrarreferencia | Detalle de la referencia recibida; `POST /api/referencias/{id}/contrarreferencia`; estado CONTRARREFERIDA |
| RF14 | El CMI confirma la recepción | `ContrarreferenciaRepository`: descarga en paralelo con `supervisorScope` y confirmación con `@Update`; estado CERRADA en ambos lados |
| RF15 | Panel comparativo entre la línea base y el piloto | Tabla `medicion_proceso` (Room v5), `Indicadores`, `PanelRepository`, `Comparacion`, pestaña Panel del CMI. El hospital no lo ve (5.3b no se hizo) |
| RF16 | Datos de prueba, catálogo CIE-10 y diagnósticos no pertinentes | `DatosIniciales`, `Sembrador` (muestra de 30 códigos) |
| RF17 | Cargar los datos anonimizados de la validación | `LectorCsvValidacion`, `ImportacionRepository`, tarjeta de Inicio del CMI; cada carga se audita (`CARGA_VALIDACION`). Con datos **simulados** (D4) |

| RNF | Qué pide | Dónde está |
|---|---|---|
| RNF10 | Comunicación cifrada por HTTPS | Render termina TLS; la release solo acepta `https://` (`network_security_config` y bloqueo en el cliente Ktor) |
| RNF15 | Menos de 2 s con hasta 10 000 registros | `RendimientoTest` en el emulador: auditoría con 10 000 registros en 33 ms y 14 ms con filtros; panel con 2 000 referencias en 695 ms |
| RNF24 | API desplegada en la nube | `servidor/Dockerfile`, `docs/DESPLIEGUE_NUBE.md` (Render, plan gratuito) |

## Conteo de pruebas

| Proyecto | Clase | Pruebas |
|---|---|---|
| App (local) | ReferenciaRepositoryTest | 35 |
| | AutorizacionRepositoryTest | 29 |
| | KtorServidorApiTest | 24 |
| | ReglasAutorizacionTest | 12 |
| | ResumenRepositoryTest | 12 |
| | PacienteRepositoryTest | 11 |
| | PaqueteFhirTest | 11 |
| | RecibidasRepositoryTest | 11 |
| | ContrarreferenciaRepositoryTest | 10 |
| | LectorCsvValidacionTest | 9 |
| | AuditoriaTest | 8 |
| | IndicadoresTest | 8 |
| | AuthRepositoryTest | 6 |
| | PanelRepositoryTest | 6 |
| | SesionServidorRepositoryTest | 6 |
| | ComparacionTest | 5 |
| | DatosInicialesTest | 5 |
| | HashClaveTest | 5 |
| | ImportacionRepositoryTest | 5 |
| | LectorPaqueteFhirTest | 5 |
| | PertinenciaTest | 4 |
| | AlmacenTokenTest | 3 |
| | VencimientoAutomaticoTest | 3 |
| | **Subtotal** | **233** |
| App (instrumentada) | AppDatabaseTest (29), MigracionTest (3) y RendimientoTest (2) | **34** |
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
| **Total** | | **370** |

## Matriz de seguridad (estilo OWASP Mobile Top 10)

| Control | Estado | Evidencia |
|---|---|---|
| M1 Credenciales | Token JWT solo en memoria, 30 minutos, revocable al cerrar sesión. Claves con PBKDF2 | Device Explorer sin `shared_prefs`; Database Inspector sin token |
| M2 Cadena de suministro | Inventario con fecha de revisión; Dependabot configurado; sqlite-jdbc actualizado. Exposed 0.47 sin actualizar (cambio mayor) | `docs/INVENTARIO_DEPENDENCIAS.md`, `.github/dependabot.yml` |
| M3 AuthN/AuthZ | Login, roles CMI y HOSPITAL en el servidor, origen tomado del token (anti-IDOR) | 401 sin token; 403 por rol; pruebas `AutenticacionApiTest` |
| M4 Validación | Validación en la app y en el servidor; consultas parametrizadas | Pruebas del servicio y de la API |
| M5 Comunicaciones | HTTPS en la nube (Render); la release rechaza `http://` en la configuración y en el cliente. Sin pinning | `network_security_config.xml`, `fueraDeDebugUnaDireccionHttpSeBloqueaAntesDeConectar` |
| M6 Privacidad | Código anonimizado, consentimiento explícito y registro de cada acceso permitido o denegado (RF11). La carga CSV rechaza columnas con datos personales | Patient del paquete sin nombre ni DNI; pestaña Auditoría; `AuditoriaApiTest`; `LectorCsvValidacionTest` |
| M7 Protección binaria | R8 sobre todo el APK de release (código propio ofuscado) | `mapping.txt` del build release; release probada en el emulador |
| M8 Configuración | `allowBackup="false"`; HTTP solo en debug | `AndroidManifest.xml` |
| M9 Almacenamiento | Token fuera del almacenamiento; sin copia en la nube ni transferencia a otro teléfono; la base no está cifrada | Database Inspector; `data_extraction_rules.xml` y `backup_rules.xml` |
| M10 Criptografía | PBKDF2, SHA-256 y HMAC-SHA256; sin MD5 | `clave_hash` con formato `pbkdf2:...` |

## Limitaciones conocidas

- El catálogo CIE-10 es una muestra de 30 códigos; las marcas de "no pertinente"
  y la lista de especialidades son de ejemplo.
- El paquete FHIR es un subconjunto inspirado en la guía del MINSA, sin declarar
  sus perfiles: identifica al paciente con un código anonimizado y no incluye
  Profesional.
- El TLS lo pone Render: no hay certificate pinning, y en local (debug) se sigue usando HTTP.
- La base del servidor en la nube (SQLite) es efímera: se pierde en cada despliegue o
  reinicio. Para la demostración, desplegar y cargar los datos el mismo día.
- La validación usa datos **simulados** (`datos/validacion-ejemplo.csv`): la DIRIS no entregó
  los datos reales a tiempo (D4). La línea base es la del informe y lo que no reporta queda
  "Sin dato".
- El panel (RF15) solo está en el CMI: la vista de lectura del hospital (5.3b) no se hizo.
- Exámenes repetidos, pasos y tiempo de registro no los mide la app: se ingresan a mano (D2).
- La release en el emulador se probó con una clave de firma de prueba; el envío JSON a través
  de HTTPS real se prueba al desplegar en Render.
- Sin MFA ni refresh tokens. Con el token vencido hay que cerrar sesión y volver a ingresar.
- La lista negra de tokens y el bloqueo de intentos viven en memoria: se pierden al
  reiniciar el servidor.
- La clave de demostración está en el código (se puede sobrescribir con `NEXO_CLAVE_DEMO` en
  el servidor). R8 ofusca los nombres, pero la cadena sigue visible al decompilar la release.
- Si se revoca una autorización con el servidor apagado, el hospital puede seguir viendo
  el resumen hasta que se le avise o la autorización venza.
- El aviso de Inicio ("Sesión iniciada con el servidor hasta las HH:mm") dice hasta cuándo vale
  el token, no si el servidor responde en ese momento.
- El consentimiento es una declaración del personal: no se captura firma del paciente.
- Los ids de referencias y autorizaciones son los de la base local del CMI. Si esa base se
  borra, chocan con los que ya tiene el servidor. La solución definitiva es identificarlos con
  un UUID; no se hizo en el Sprint 5 (D6).
- Para registrar la contrarreferencia, el hospital abre el detalle, y eso exige una autorización
  vigente: si el CMI revoca antes, el hospital ya no puede contrarreferir desde la app.
- La auditoría de la app y la del servidor son registros separados: el CMI ve el suyo y el
  hospital el del servidor. Tampoco se registran los fallos de conexión, solo las decisiones de acceso.
- La duplicidad de referencias se controla por paciente, hospital y especialidad mientras la
  referencia no esté CERRADA, en la app y en el servidor.
- Se usa HTTP sin cifrar, solo en compilaciones debug.
- Exposed sigue en 0.47.0: pasar a 1.x obliga a reescribir las tablas del servidor.

## Decisiones y ajustes al ERD

- `indicaciones` en contrarreferencia y `detalle` en registro_auditoria.
- `fecha_registro` y `fuente` en medicion_proceso: cada corte dice cuándo se guardó y de
  dónde salen sus datos (informe o piloto).
- "Incompleta" (D1): el último resumen del paciente no tiene al menos un medicamento, una
  alergia y un resultado.
