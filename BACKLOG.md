# Product Backlog y reparto del equipo — NEXO SALUD

- **Tablero en Jira:** *(agregar el enlace real del tablero antes de entregar)*
- **Evidencia visual:** *(subir la captura del tablero como `docs/tablero-jira.png` y enlazarla aquí)*
- **Repositorio:** https://github.com/Giorgio2907/NexoSalud · tags `sprint-1` a `sprint-5`

## 1. Reparto de módulos y responsables

| Integrante | Módulos y requerimientos a cargo | Pantallas / componentes principales |
| :--- | :--- | :--- |
| **Klismann Saavedra** | Núcleo clínico, catálogo CIE-10 y carga de validación (`RF02`, `RF03`, `RF04`, `RF16`, `RF17`) | Registro de pacientes anonimizados, resumen clínico, alerta de pertinencia e importación CSV |
| **Angelo Sanchez** | Autorizaciones temporales, paquete HL7 FHIR y envío (`RF05`, `RF06`, `RF08`, `RF10`) | Gestión de consentimientos, construcción del Bundle FHIR (`PaqueteFhir`) y envío desde el CMI |
| **Sebastián Peralta** | Recepción hospitalaria y contrarreferencia (`RF07`, `RF13`) | Bandeja de referencias recibidas, lectura del resumen y envío de indicaciones de retorno |
| **Noe Quispe** | Cierre de referencias, revocación y segundo plano (`RF09`, `RF14`) | Sincronización paralela de retornos, cierre (`CERRADA`), revocación y `WorkManager` |
| **Giorgio Ticona** | Autenticación, auditoría de accesos y panel comparativo (`RF01`, `RF11`, `RF12`, `RF15`) | Inicio de sesión por rol, trazabilidad con filtros e indicadores frente a la línea base |

## 2. Historias completadas (Sprints 1 al 5)

| ID | Sprint | Requerimiento / historia | Evidencia técnica en el repositorio | Responsable | Estado |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **PB-01** | Sprint 1 | **RF02:** Registrar y consultar pacientes con código anonimizado | `PacienteEntity`, `PacienteDao`; código `^[A-Z0-9-]{4,20}$` sin nombres ni DNI (`RNF04`) (`sprint-1`) | Klismann | Completado |
| **PB-02** | Sprint 1 | **RF16:** Cargar datos de prueba y catálogo CIE-10 con marca de no pertinencia | `DiagnosticoCie10Entity`, `DatosIniciales`, `Sembrador`. El catálogo es una muestra de 30 códigos y las marcas son de ejemplo (`sprint-1`) | Klismann | Completado |
| **PB-03** | Sprint 2 | **RF01:** Inicio de sesión y permisos por establecimiento | `AuthRepository`, `HashClave` (PBKDF2), navegación por perfil `CMI` / `HOSPITAL` (`sprint-2`) | Giorgio | Completado |
| **PB-04** | Sprint 2 | **RF03:** Registrar resumen clínico con CIE-10, medicamentos, alergias y resultados | `ResumenClinicoEntity`, `ItemClinicoEntity`, `ResumenRepository` (`sprint-2`) | Klismann | Completado |
| **PB-05** | Sprint 2 | **RF04:** Alerta de pertinencia según la lista CIE-10 de ejemplo | Verificación `no_pertinente` en `Pertinencia` (`sprint-2`); la decisión de mantener la referencia queda en la auditoría desde `sprint-4` | Klismann | Completado |
| **PB-06** | Sprint 2 | **RF05 y RF06:** Registrar y enviar la referencia con un subconjunto de HL7 FHIR | `PaqueteFhir`, `ReferenciaRepository`, `POST /api/referencias` (`sprint-2`); identificadores con SHA-256 desde `sprint-3` | Angelo | Completado |
| **PB-07** | Sprint 2 | **RF07:** Recibir la referencia en el hospital y consultar el resumen | `RecibidasScreen`, `LectorPaqueteFhir`, `GET /api/referencias/{id}` (`sprint-2`) | Sebastián | Completado |
| **PB-08** | Sprint 3 | **RF08 y RF09:** Registrar la autorización temporal, revocarla con aviso y vencerla | Migración v2→v3, `AutorizacionRepository`, `POST /api/autorizaciones/revocar` (`sprint-3`) | Angelo / Noe | Completado |
| **PB-09** | Sprint 3 | **RF10:** Validar la autorización vigente; JWT en memoria y seguridad OWASP | Respuesta `403` sin entregar el paquete, `AlmacenToken`, `evidencias-seguridad.ps1` (`sprint-3`) | Angelo | Completado |
| **PB-10** | Sprint 4 | **RF11 y RF12:** Auditoría de accesos y consulta con filtros | Migración v3→v4, `AuditoriaScreen`, `GET /api/auditoria` (`sprint-4`) | Giorgio | Completado |
| **PB-11** | Sprint 4 | **RF13 y RF14:** Contrarreferencia del hospital y cierre en el CMI | `POST /api/referencias/{id}/contrarreferencia`, `ContrarreferenciaRepository` con `supervisorScope` y `@Update` (`sprint-4`) | Sebastián / Noe | Completado |
| **PB-12** | Sprint 5 | **RF15:** Panel comparativo entre línea base y piloto | Migración v4→v5 (`medicion_proceso`), `Indicadores`, `PanelScreen` (`sprint-5`) | Giorgio | Completado |
| **PB-13** | Sprint 5 | **RF17:** Carga de datos anonimizados de validación vía CSV | `LectorCsvValidacion`, `ImportacionRepository`; con datos simulados mientras no lleguen los de la DIRIS (`sprint-5`) | Klismann | Completado |
| **PB-14** | Sprint 5 | **RNF10, RNF24 y RNF15:** HTTPS en Render, R8, vencimiento con WorkManager y túnel ADB | `servidor/Dockerfile` (desplegado en `https://nexosalud.onrender.com`), `VencimientoWorker`, `RendimientoTest`, `scripts/tunel-adb.ps1` (`sprint-5`) | Equipo / Noe | Completado |

## 3. Ítems pendientes (backlog futuro, post-piloto)

| ID | Categoría | Descripción | Justificación | Estado |
| :--- | :--- | :--- | :--- | :--- |
| **PB-15** | Deuda técnica | Sustituir los ids autoincrementales locales por **UUID** | Evitar colisiones en el servidor al reinstalar la app o borrar sus datos | Pendiente |
| **PB-16** | Mejora funcional | Vista de indicadores de solo lectura en el perfil **Hospital** | El panel se calcula con la base local del CMI; el hospital necesitaría un endpoint de indicadores en el servidor | Pendiente |
| **PB-17** | Producción | Migrar SQLite del servidor a **PostgreSQL** persistente | El plan gratuito de Render borra el disco en cada despliegue o reinicio | Pendiente |
| **PB-18** | Seguridad | MFA para administradores y certificate pinning | Declarados en la matriz OWASP (M3 y M5) | Pendiente |
| **PB-19** | Privacidad | Política de privacidad y retención de datos, incluida la auditoría | Declarado en la matriz OWASP (M6) | Pendiente |
| **PB-20** | Mejora funcional | Permitir la contrarreferencia aunque la autorización haya sido revocada | Hoy el formulario está en el detalle, que exige una autorización vigente | Pendiente |
