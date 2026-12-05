# Inventario de dependencias

Fecha de revisión: 04/12/2026. El responsable de cada fila puede cambiarse.
Verificar contra `gradle/libs.versions.toml` y `servidor/build.gradle.kts`.

## App Android

| Componente | Versión | Para qué sirve | Responsable |
|---|---|---|---|
| Android Gradle Plugin | 9.5.3 | Compilar la app | Imanol |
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
| Ktor server (core, netty, config-yaml, auth, auth-jwt, content-negotiation) | versión del proyecto base del profesor (verificar) | Servidor HTTP y JWT | Klismann |
| Exposed | 0.47.0 | ORM | Angelo |
| sqlite-jdbc | 3.46.1.3 | Controlador de SQLite | Angelo |
| java-jwt (transitiva de auth-jwt) | verificar | Firma de tokens | Noe |
| logback-classic | versión del catálogo | Registros | Noe |

## Escaneo

Dependabot está configurado (`.github/dependabot.yml`). Después de subir el repositorio,
guardar la captura de `Security > Dependabot alerts` en `evidencias/`.
Las vulnerabilidades críticas abiertas bloquean la liberación.