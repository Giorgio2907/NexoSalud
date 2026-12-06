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
| Registro de auditoría (RF11) | App y servidor, por separado | Saber quién accedió, cuándo, a qué paciente y con qué resultado | Cada establecimiento | A definir |
| Indicadores del panel (`medicion_proceso`, RF15) | App | Comparar la línea base con el piloto | CMI El Progreso | Mientras dure la evaluación |
| Datos de validación cargados por CSV (RF17) | App (como pacientes y resúmenes) | Validar el piloto con casos reales anonimizados | DIRIS Lima Norte | Hasta cerrar la validación |

**No se almacena:** nombre, DNI, fecha de nacimiento, dirección ni teléfono del paciente.
El servidor rechaza un paquete que los incluya. La carga por CSV (RF17) rechaza el archivo
completo si trae columnas de datos personales y rechaza la fila con 8 dígitos seguidos
(posible DNI); el intento queda en la auditoría.

**Pendiente:** política de privacidad y mecanismo de eliminación de datos.
