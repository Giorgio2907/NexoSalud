# Matriz de evidencias OWASP Mobile Top 10 2024

Estado al cierre del Sprint 5 (06/12/2026). Datos ficticios y simulados; piloto académico.

Leyenda: **Aceptada** · **Aceptada con reservas** · **Parcial** · **Rechazada** · **Pendiente**.
Las pruebas automáticas corren en un entorno local: no sustituyen un pentest ni un
análisis SAST/DAST, que no se realizaron.

| Control | Evidencia aceptada (dónde está) | Brecha o evidencia rechazada | Estado | ¿Bloquea la liberación? |
|---|---|---|---|---|
| **M1 Credenciales** | El token vive solo en memoria (`AlmacenToken`, `AlmacenTokenTest`).<br>JWT de 30 minutos (`ServicioTokenTest`).<br>Cierre de sesión revoca el token (`elCierreDeSesionRevocaElTokenAlInstante`).<br>Claves con PBKDF2 y sal (app y servidor).<br>Secreto JWT desde `NEXO_JWT_SECRET`.<br>Bloqueo tras 5 fallos (429).<br>Captura: SharedPreferences sin token | Clave de demostración `Nexo2026!` en el código (`DatosIniciales`, `SembradorUsuarios`).<br>Sin OAuth2/OIDC ni refresh tokens | Parcial | Sí, por la clave de demostración |
| **M2 Cadena de suministro** | Inventario con versiones, responsables y fecha de revisión (`INVENTARIO_DEPENDENCIAS.md`).<br>Dependabot configurado para la app y el servidor (`.github/dependabot.yml`); sus propuestas son el escaneo.<br>sqlite-jdbc 3.46.1.3 → 3.54.1.0; las 103 pruebas del servidor pasan | Exposed 0.47.0 sin actualizar: 1.x es un cambio mayor de API.<br>Falta activar Dependabot alerts y guardar la captura de `Security > Dependabot alerts`.<br>Versiones menores de la app sin actualizar | Parcial | Sí, si las alertas muestran un CVE crítico abierto |
| **M3 AuthN/AuthZ** | Roles CMI y HOSPITAL comprobados en el servidor.<br>Sin token: 401. Rol incorrecto: 403.<br>Origen ajeno: 403 (anti-IDOR).<br>Rol inventado en el cuerpo: ignorado.<br>Token vencido, falso, de otra firma o sin vencimiento: 401.<br>Pruebas: `AutenticacionApiTest`, `FlujoCompletoTest`.<br>Script `scripts/evidencias-seguridad.ps1` | Sin MFA.<br>No se comprueba que un usuario HOSPITAL pertenezca a *este* hospital.<br>Sin pentest independiente | Aceptada con reservas | Sí para administradores (MFA) |
| **M4 Validación** | Validación en app, servicio y `ValidadorPaqueteFhir`.<br>Consultas parametrizadas (Room y Exposed).<br>JSON malformado, tipo incorrecto y campos fuera de rango: 400.<br>Inyección SQL en código y login rechazada; texto con SQL guardado literal.<br>Pruebas: `ValidacionApiTest`, `PacienteRepositoryTest`, `AppDatabaseTest` | Sin límite global del tamaño del cuerpo.<br>Límite de intentos solo en el login.<br>Sin pentest de validación | Aceptada con reservas | No |
| **M5 Comunicaciones** | Servidor en Render con HTTPS (TLS de la plataforma, `docs/DESPLIEGUE_NUBE.md`).<br>Release: `network_security_config` sin tráfico en claro.<br>Como el motor CIO de Ktor no aplica esa configuración, el cliente también bloquea `http://` fuera de debug (`fueraDeDebugUnaDireccionHttpSeBloqueaAntesDeConectar`, `rechazaHttpEnReleaseYLoAceptaEnDebug`).<br>Release probada: "Probar conexión" con `http://` responde "Use una dirección https://".<br>Desplegado en `https://nexosalud.onrender.com`: captura del candado (`s5-https-candado.png`), script de seguridad contra la nube con todos los códigos esperados (`s5-script-seguridad-nube.png`) y la app conectada por HTTPS (`s5-app-conectada-https.png`) | Sin certificate pinning (decisión: el certificado de Render rota y un pin vencido dejaría la app sin conexión en la demo).<br>Debug sigue aceptando HTTP para el servidor local | Aceptada con reservas | No |
| **M6 Privacidad** | Solo código anonimizado; el servidor rechaza nombre, nacimiento, teléfono y dirección.<br>Consentimiento explícito en la autorización.<br>Vigencia limitada.<br>Inventario de datos (`INVENTARIO_DATOS.md`).<br>Auditoría de cada acceso permitido o denegado en la app y en el servidor (RF11, `AuditoriaApiTest`, `AuditoriaTest`) | Sin política de privacidad en la app.<br>Sin eliminación ni exportación de datos.<br>Retención sin definir, también la de la auditoría | Parcial | Sí |
| **M7 Protección binaria** | R8 sobre todo el APK de release (`optimization { enable = true }`, sin `packageScope`): el código propio queda ofuscado (`mapping.txt`).<br>Reglas en `src/main/keepRules/rules.keep`.<br>Release firmada con clave de prueba e instalada en el emulador: abre, inicia sesión, carga el CSV y muestra el panel.<br>Sin API keys reales en el código | La clave de demostración sigue visible como texto al decompilar (decisión del grupo: se declara, no se quita antes de la exposición).<br>Sin MobSF ni detección de root o de manipulación | Aceptada con reservas | Sí, para producción, por la clave de demostración |
| **M8 Configuración** | `allowBackup=false`.<br>HTTP solo en debug.<br>Servidor sin Swagger ni endpoints de prueba.<br>Solo `/` y `/salud` son públicos.<br>Secretos desde variables de entorno.<br>Errores sin trazas | No hay un perfil de producción separado.<br>Revisar los logs de la app | Aceptada con reservas | No |
| **M9 Almacenamiento** | Token y clave fuera del almacenamiento.<br>Backup desactivado, y además `data_extraction_rules.xml` excluye todo de la copia en la nube y de la transferencia a otro teléfono (Android 12 o más).<br>Base en la carpeta privada de la app | **Room y la base del servidor sin cifrar, con datos clínicos** (diagnósticos y alergias) | **Rechazada** | **Sí** |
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
| Tokens inseguros | 0 | En memoria, de 30 minutos y revocables; por HTTPS en la nube |
| Secretos en el repositorio | 0 | 1 excepción declarada: clave de demostración |
| CVE crítico abierto | 0 | Pendiente de la captura de Dependabot alerts |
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
6. El motor CIO de Ktor no respeta `network_security_config`: la release podía hablar por
   `http://`. Se agregó un bloqueo en el propio cliente (M5).
7. R8 con `packageScope` dejaba el código propio sin ofuscar, y al incluirlo la release se
   cerraba al abrir (`IllegalAccessError`). Se aplica R8 a todo el APK (M7).
8. La carga CSV rechaza el archivo entero si trae columnas con datos personales, y lo
   registra en la auditoría como DENEGADO (M6, RF17).
9. En Android 12 o más, `allowBackup="false"` no impide pasar los datos a un teléfono nuevo, y
   las reglas de extracción eran las de la plantilla: ahora excluyen todo (M9).

## Plan

Cifrado de la base (SQLCipher); política de privacidad y eliminación de datos; MFA;
Exposed 1.x; certificate pinning con pines de respaldo; quitar la clave de demostración
de la release; ids con UUID.
eliminación de datos; R8 en release; MFA; escaneo de dependencias con informe.
