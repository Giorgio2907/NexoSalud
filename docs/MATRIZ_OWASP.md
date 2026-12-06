# Matriz de evidencias OWASP Mobile Top 10 2024

Estado a la fecha de cierre del Sprint 3 (04/12/2026). Datos ficticios; piloto académico.

Leyenda: **Aceptada** · **Aceptada con reservas** · **Parcial** · **Rechazada** · **Pendiente**.
Las pruebas automáticas corren en un entorno local: no sustituyen un pentest ni un
análisis SAST/DAST, que no se realizaron.

| Control | Evidencia aceptada (dónde está) | Brecha o evidencia rechazada | Estado | ¿Bloquea la liberación? |
|---|---|---|---|---|
| **M1 Credenciales** | El token vive solo en memoria (`AlmacenToken`, `AlmacenTokenTest`).<br>JWT de 30 minutos (`ServicioTokenTest`).<br>Cierre de sesión revoca el token (`elCierreDeSesionRevocaElTokenAlInstante`).<br>Claves con PBKDF2 y sal (app y servidor).<br>Secreto JWT desde `NEXO_JWT_SECRET`.<br>Bloqueo tras 5 fallos (429).<br>Captura: SharedPreferences sin token | Clave de demostración `Nexo2026!` en el código (`DatosIniciales`, `SembradorUsuarios`).<br>Sin OAuth2/OIDC ni refresh tokens | Parcial | Sí, por la clave de demostración |
| **M2 Cadena de suministro** | Inventario con versiones y responsables (`INVENTARIO_DEPENDENCIAS.md`).<br>Dependabot configurado (`.github/dependabot.yml`) | Sin informe de escaneo todavía.<br>Versiones antiguas sin verificar (Exposed 0.47.0, sqlite-jdbc 3.46.1.3) | Pendiente | Sí, hasta tener el informe |
| **M3 AuthN/AuthZ** | Roles CMI y HOSPITAL comprobados en el servidor.<br>Sin token: 401. Rol incorrecto: 403.<br>Origen ajeno: 403 (anti-IDOR).<br>Rol inventado en el cuerpo: ignorado.<br>Token vencido, falso, de otra firma o sin vencimiento: 401.<br>Pruebas: `AutenticacionApiTest`, `FlujoCompletoTest`.<br>Script `scripts/evidencias-seguridad.ps1` | Sin MFA.<br>No se comprueba que un usuario HOSPITAL pertenezca a *este* hospital.<br>Sin pentest independiente | Aceptada con reservas | Sí para administradores (MFA) |
| **M4 Validación** | Validación en app, servicio y `ValidadorPaqueteFhir`.<br>Consultas parametrizadas (Room y Exposed).<br>JSON malformado, tipo incorrecto y campos fuera de rango: 400.<br>Inyección SQL en código y login rechazada; texto con SQL guardado literal.<br>Pruebas: `ValidacionApiTest`, `PacienteRepositoryTest`, `AppDatabaseTest` | Sin límite global del tamaño del cuerpo.<br>Límite de intentos solo en el login.<br>Sin pentest de validación | Aceptada con reservas | No |
| **M5 Comunicaciones** | HTTP permitido solo en compilaciones debug | **HTTP sin TLS: la clave y el token viajan en claro.**<br>Sin certificate pinning | **Rechazada** | **Sí** |
| **M6 Privacidad** | Solo código anonimizado; el servidor rechaza nombre, nacimiento, teléfono y dirección.<br>Consentimiento explícito en la autorización.<br>Vigencia limitada.<br>Inventario de datos (`INVENTARIO_DATOS.md`).<br>Auditoría de cada acceso permitido o denegado en la app y en el servidor (RF11, `AuditoriaApiTest`, `AuditoriaTest`) | Sin política de privacidad en la app.<br>Sin eliminación ni exportación de datos.<br>Retención sin definir, también la de la auditoría | Parcial | Sí |
| **M7 Protección binaria** | Sin API keys reales en el código | Sin R8 ni ofuscación en release.<br>Sin MobSF.<br>La clave de demostración estaría visible al decompilar | Pendiente | Sí, si expone la clave |
| **M8 Configuración** | `allowBackup=false`.<br>HTTP solo en debug.<br>Servidor sin Swagger ni endpoints de prueba.<br>Solo `/` y `/salud` son públicos.<br>Secretos desde variables de entorno.<br>Errores sin trazas | No hay un perfil de producción separado.<br>Revisar los logs de la app | Aceptada con reservas | No |
| **M9 Almacenamiento** | Token y clave fuera del almacenamiento.<br>Backup desactivado.<br>Base en la carpeta privada de la app | **Room y la base del servidor sin cifrar, con datos clínicos** (diagnósticos y alergias) | **Rechazada** | **Sí** |
| **M10 Criptografía** | PBKDF2-HMAC-SHA256 con sal.<br>HMAC-SHA256 para JWT, SHA-256 para identificadores.<br>`SecureRandom`.<br>Comparación de tiempo constante.<br>MD5 eliminado | La app usa 120 000 iteraciones y el servidor 600 000 | Aceptada | No |

## Matriz de roles (M3)

| Operación | CMI | HOSPITAL | Sin sesión |
|---|---|---|---|
| `GET /` y `GET /salud` | Sí | Sí | Sí |
| `POST /api/auth/login` | Sí | Sí | Sí |
| `POST /api/auth/logout` | Sí | Sí | 401 |
| `POST /api/referencias` | Sí (solo su origen) | 403 | 401 |
| `GET /api/referencias` y `/{id}` | 403 | Sí (si la autorización rige) | 401 |
| `POST /api/autorizaciones/revocar` | Sí (solo las suyas) | 403 | 401 |

Propietario funcional de cada rol: jefatura del CMI y jefatura del hospital (a definir con la DIRIS).

## Criterio maestro de aceptación

| Métrica | Umbral | Estado |
|---|---|---|
| Hallazgos críticos | 0 | No verificable: no hubo pentest ni SAST/DAST |
| Broken Access Control | 0 | 0 en las pruebas automáticas; sin pentest independiente |
| SQL Injection | 0 | 0 en las pruebas; consultas parametrizadas |
| Tokens inseguros | 0 | En memoria, de 30 minutos y revocables; **viajan sin TLS** |
| Secretos en el repositorio | 0 | 1 excepción declarada: clave de demostración |
| CVE crítico abierto | 0 | Sin verificar (pendiente el escaneo) |
| MFA administrativo | 100 % | 0 % |
| Datos sensibles sin cifrar | 0 | No cumple |
| Política de privacidad | Publicada | No |
| Pentest, SAST, DAST | Aprobados | No realizados |
| Revisión OWASP Mobile Top 10 | Completa | Hecha (este documento) |

**Conclusión:** no cumple el criterio de liberación a producción. Es aceptable para el
piloto académico con datos ficticios, con estas limitaciones declaradas.

## Hallazgos propios que se corrigieron

1. `UUID.nameUUIDFromBytes` usaba MD5 por dentro: se reemplazó por SHA-256 (M10).
2. `allowBackup` estaba activo por la plantilla: se desactivó (M9).
3. El servidor no autenticaba a nadie: se agregó JWT, roles y anti-IDOR (M3).
4. Un reintento viejo podía deshacer una revocación: el servidor recuerda las revocadas (M3).
5. Una revocación local no llegaba al hospital: se avisa de inmediato y se reintenta (M3).

## Plan

TLS y certificate pinning; cifrado de la base (SQLCipher); política de privacidad y
eliminación de datos; R8 en release; MFA; escaneo de dependencias con informe.