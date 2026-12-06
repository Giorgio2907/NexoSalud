# Inventario de dependencias

Fecha de revisión: 06/12/2026 (Sprint 5, paso 5.6b). El responsable de cada fila puede cambiarse.
Verificar contra `gradle/libs.versions.toml`, `servidor/build.gradle.kts` y
`servidor/settings.gradle.kts`.

## App Android

| Componente | Versión | Para qué sirve | Responsable |
|---|---|---|---|
| Android Gradle Plugin | 9.5.3 | Compilar la app (incluye R8 9.5) | Imanol |
| Kotlin | 2.2.10 | Lenguaje | Imanol |
| KSP | 2.2.10-2.0.2 | Genera código de Room y Hilt | Imanol |
| Compose BOM | 2026.02.01 | Interfaz | Klismann |
| Navigation Compose | 2.8.9 | Navegación | Klismann |
| Room | 2.8.0 | Base de datos local | Angelo |
| Hilt | 2.59.2 | Inyección de dependencias | Sebastián |
| Ktor Client (core, cio, content-negotiation, serialization) | 3.3.1 | Cliente HTTP | Klismann |
| kotlinx.serialization-json | 1.9.0 | JSON | Klismann |
| JUnit, androidx.test, Room testing, Ktor client mock | según el catálogo | Pruebas | Noe |

## Servidor

| Componente | Versión | Para qué sirve | Responsable |
|---|---|---|---|
| Ktor server (core, netty, config-yaml, auth, auth-jwt, content-negotiation) | 3.6.1 (`ktor-version-catalog`) | Servidor HTTP y JWT | Klismann |
| Kotlin (servidor) | 2.4.20 | Lenguaje | Klismann |
| Exposed | 0.47.0 | ORM | Angelo |
| sqlite-jdbc | **3.54.1.0** (antes 3.46.1.3) | Controlador de SQLite | Angelo |
| java-jwt (transitiva de auth-jwt) | la que trae Ktor 3.6.1 | Firma de tokens | Noe |
| logback-classic | 1.6.3 | Registros | Noe |
| Imagen base (Docker) | `eclipse-temurin:21-jdk` para compilar, `eclipse-temurin:21-jre` para ejecutar | Despliegue en la nube (RNF24) | Klismann |

## Escaneo (M2)

- Dependabot está configurado (`.github/dependabot.yml`) para la app (`/`) y el servidor
  (`/servidor`), con revisión semanal. Al 06/12/2026 tenía abiertas propuestas de
  actualización para Navigation, Hilt, Kotlin, kotlinx.serialization, Room, Ktor, Exposed
  y sqlite-jdbc.
- **Aplicada en el Sprint 5:** sqlite-jdbc 3.46.1.3 → 3.54.1.0. Las 103 pruebas del
  servidor siguen pasando.
- **No aplicada:** Exposed 0.47.0 → 1.x. Es un cambio mayor de API (paquetes y DSL nuevos)
  que obliga a reescribir las tablas y los repositorios del servidor. Queda como deuda
  técnica declarada en la matriz.
- Las demás propuestas de Dependabot (versiones menores de la app) quedan para después de
  la exposición, para no cambiar dependencias sin volver a correr todo.
- Falta: activar **Dependabot alerts** en GitHub (Settings → Code security) y guardar la
  captura de `Security > Dependabot alerts` en `evidencias/`. Las vulnerabilidades críticas
  abiertas bloquean la liberación.
