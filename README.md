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

## Limitaciones conocidas

- El catálogo CIE-10 es una muestra de 30 códigos; las marcas de "no pertinente"
  y la lista de especialidades son de ejemplo.
- El paquete FHIR es un subconjunto inspirado en la guía del MINSA, sin declarar
  sus perfiles: identifica al paciente con un código anonimizado y no incluye
  Profesional.
- El servidor no autentica las peticiones.
- Se usa HTTP sin cifrar, solo en compilaciones debug.
- La base de la app se recrea si cambia el esquema (migración destructiva).
- Faltan autorización del paciente, auditoría, contrarreferencia y panel.
- Sin TLS: la clave y el token viajan en claro. Es lo primero a resolver antes de un uso real.
- Sin MFA ni refresh tokens. Con el token vencido hay que cerrar sesión y volver a ingresar.
