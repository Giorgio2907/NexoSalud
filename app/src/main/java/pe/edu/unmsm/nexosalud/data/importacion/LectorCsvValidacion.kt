package pe.edu.unmsm.nexosalud.data.importacion

data class FilaValidacion(
    val linea: Int,
    val codigo: String,
    val cie10: String,
    val medicamentos: List<String>,
    val alergias: List<String>,
    val resultados: List<String>
)

data class FilaRechazada(val linea: Int, val motivo: String)

data class LecturaCsv(val filas: List<FilaValidacion>, val rechazadas: List<FilaRechazada>)

// RF17 y RNF04: lee el CSV anonimizado de la DIRIS sin Room ni Android.
// Ante un dato personal, se rechaza: primero el archivo completo, luego la fila.
object LectorCsvValidacion {

    val ENCABEZADO = listOf("codigo_anonimizado", "cie10", "medicamentos", "alergias", "resultados")
    private val PROHIBIDAS = setOf("nombre", "nombres", "apellidos", "dni", "telefono", "direccion")
    private val REGLA_CODIGO = Regex("^[A-Z0-9-]{4,20}$")
    private val POSIBLE_DNI = Regex("\\b\\d{8}\\b")
    private const val BOM = "\uFEFF"

    // Lee el texto CSV y lo convierte en filas validadas
    fun leer(texto: String): LecturaCsv {
        // El BOM lo agrega Excel al guardar como "CSV UTF-8"
        val lineas = texto.removePrefix(BOM).lines()
            .mapIndexed { i, l -> (i + 1) to l.trim() }
            .filter { (_, l) -> l.isNotEmpty() && !l.startsWith("#") }
        require(lineas.isNotEmpty()) { "El archivo está vacío" }

        val encabezado = lineas.first().second.split(';').map { it.trim().lowercase() }
        // También "nombre_completo" o "dni_paciente": cualquier columna que nombre un dato personal
        require(encabezado.none { columna -> PROHIBIDAS.any { columna.contains(it) } }) {
            "El archivo trae columnas con datos personales: no se carga nada"
        }
        require(encabezado == ENCABEZADO) {
            "El encabezado debe ser: ${ENCABEZADO.joinToString(";")}"
        }

        val filas = mutableListOf<FilaValidacion>()
        val rechazadas = mutableListOf<FilaRechazada>()
        for ((numero, linea) in lineas.drop(1)) {
            val celdas = linea.split(';').map { it.trim() }
            when {
                celdas.size != ENCABEZADO.size ->
                    rechazadas += FilaRechazada(numero, "Tiene ${celdas.size} columnas y deben ser ${ENCABEZADO.size}")
                !REGLA_CODIGO.matches(celdas[0].uppercase()) ->
                    rechazadas += FilaRechazada(numero, "Código anonimizado no válido")
                celdas.any { POSIBLE_DNI.containsMatchIn(it) } ->
                    rechazadas += FilaRechazada(numero, "Parece contener un DNI")
                else -> filas += FilaValidacion(
                    linea = numero,
                    codigo = celdas[0].uppercase(),
                    cie10 = celdas[1].uppercase(),
                    medicamentos = valores(celdas[2]),
                    alergias = valores(celdas[3]),
                    resultados = valores(celdas[4])
                )
            }
        }
        return LecturaCsv(filas, rechazadas)
    }

    // Varios valores en una celda van separados por "|"
    private fun valores(celda: String) = celda.split('|').map { it.trim() }.filter { it.isNotEmpty() }
}
