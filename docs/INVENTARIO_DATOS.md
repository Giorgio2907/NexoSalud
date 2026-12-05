# Inventario de datos

Datos ficticios en el piloto. La retención real debe definirla la DIRIS Lima Norte.

| Dato | Dónde se guarda | Finalidad | Propietario | Retención |
|---|---|---|---|---|
| Código anonimizado del paciente | App y servidor | Identificar al paciente sin nombre ni DNI | CMI El Progreso | A definir |
| Diagnóstico CIE-10 | App y servidor (dentro del paquete) | Continuidad de la atención | CMI El Progreso | A definir |
| Alergias, medicamentos y resultados | App y servidor (dentro del paquete) | Continuidad de la atención | CMI El Progreso | A definir |
| Autorización (hospital, fechas, estado) | App y servidor | Probar el consentimiento del paciente | CMI El Progreso | A definir |
| Usuario que registra | App (id) | Trazabilidad | Cada establecimiento | Mientras exista la cuenta |
| Nombre de usuario y hash de clave | App y servidor | Autenticación | Cada establecimiento | Mientras exista la cuenta |
| Token de sesión | Solo en memoria de la app | Autorizar las peticiones | No se guarda | 30 minutos |

**No se almacena:** nombre, DNI, fecha de nacimiento, dirección ni teléfono del paciente.
El servidor rechaza un paquete que los incluya.

**Pendiente:** política de privacidad, mecanismo de eliminación de datos y registro de accesos.