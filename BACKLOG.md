# Product Backlog y Reparto del Equipo — NEXO SALUD

## 1. Reparto de Módulos y Responsables

| Integrante | Módulos y Requerimientos a cargo | Pantallas / Componentes principales |
| :--- | :--- | :--- |
| **Klismann Saavedra** | Núcleo clínico, catálogo CIE-10 y carga de validación (`RF02`, `RF03`, `RF04`, `RF16`, `RF17`) | Registro de pacientes anonimizados, resumen clínico, alerta de pertinencia e importación CSV |
| **Angelo Sanchez** | Autorizaciones temporales, paquete HL7 FHIR y envío (`RF05`, `RF06`, `RF08`, `RF10`) | Gestión de consentimientos, constructor de Bundle JSON FHIR y envío desde CMI |
| **Sebastián Peralta** | Recepción hospitalaria y contrarreferencia (`RF07`, `RF13`) | Bandeja de referencias recibidas, lectura de resumen y envío de indicaciones de retorno |
| **Noe Quispe** | Cierre de referencias, revocación y segundo plano (`RF09`, `RF14`) | Sincronización paralela de retornos, cierre (`CERRADA`), revocación y `WorkManager` |
| **Giorgio Ticona** | Autenticación, auditoría de accesos y panel comparativo (`RF01`, `RF11`, `RF12`, `RF15`) | Inicio de sesión por rol, trazabilidad con filtros e indicadores frente a línea base |

---

## 2. Backlog del MVP (Completado — Sprints 1 al 5)

| ID | Sprint | Historia / Requerimiento | Criterios de entrega (Done) | Responsable | Estado |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **PB-01** | Sprint 1 | **RF02:** Pacientes anonimizados | Solo código `^[A-Z0-9-]{4,20}$`, bloqueo estricto de nombres y DNI (`RNF04`) | Klismann | Completado |
| **PB-02** | Sprint 1 | **RF16:** Catálogo CIE-10 y datos iniciales | Sembrado de catálogo con marca `no_pertinente` de DIRIS Lima Norte | Klismann | Completado |
| **PB-03** | Sprint 2 | **RF01:** Inicio de sesión y roles | Claves con PBKDF2, separación de vistas `CMI` y `HOSPITAL` | Giorgio | Completado |
| **PB-04** | Sprint 2 | **RF03 y RF04:** Resumen clínico y alerta CIE-10 | Diagnóstico obligatorio + alerta automática si figura como no pertinente | Klismann | Completado |
| **PB-05** | Sprint 2 | **RF05 y RF06:** Envío de referencia HL7 FHIR | Bundle JSON estándar MINSA con hashes SHA-256 vía `POST /api/referencias` | Angelo | Completado |
| **PB-06** | Sprint 2 | **RF07:** Recepción en Hospital | Consulta del resumen estructurado sin redigitar (`GET /api/referencias/{id}`) | Sebastián | Completado |
| **PB-07** | Sprint 3 | **RF08, RF09 y RF10:** Autorización y seguridad | Permiso con vigencia, revocación inmediata (`403` al expirar) y JWT en memoria | Angelo / Noe | Completado |
| **PB-08** | Sprint 4 | **RF11 y RF12:** Auditoría de accesos | Registro automático de `PERMITIDO` / `DENEGADO` y filtros por paciente/fecha/resultado | Giorgio | Completado |
| **PB-09** | Sprint 4 | **RF13 y RF14:** Contrarreferencia y cierre | Envío único 1:1 desde hospital y confirmación de cierre (`CERRADA`) en CMI | Sebastián / Noe | Completado |
| **PB-10** | Sprint 5 | **RF15 y RF17:** Panel comparativo y CSV | Indicadores piloto vs línea base, carga CSV sin DNI y `WorkManager` cada 15 min | Giorgio / Klismann | Completado |

---

## 3. Ítems Pendientes (Backlog Futuro — Post-Piloto)

| ID | Descripción del pendiente | Dependencia / Justificación técnica | Estado |
| :--- | :--- | :--- | :--- |
| **PB-11** | Migrar IDs autoincrementales locales a **UUID** | Evitar colisiones en el servidor si se reinstala la app o se borran datos locales | Pendiente |
| **PB-12** | Panel de indicadores de solo lectura en **Hospital** | Actualmente los resúmenes clínicos completos residen en el nodo CMI | Pendiente |
| **PB-13** | Migrar SQLite del servidor a **PostgreSQL** persistente | El contenedor gratuito de Render reinicia el disco efímero en cada despliegue | Pendiente |
