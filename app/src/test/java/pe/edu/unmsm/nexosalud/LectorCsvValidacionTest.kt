package pe.edu.unmsm.nexosalud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.importacion.LectorCsvValidacion

class LectorCsvValidacionTest {

    private val encabezado = "codigo_anonimizado;cie10;medicamentos;alergias;resultados"

    private fun errorDe(texto: String): String? =
        try {
            LectorCsvValidacion.leer(texto)
            null
        } catch (e: IllegalArgumentException) {
            e.message
        }

    @Test
    fun leeUnArchivoValido() {
        val r = LectorCsvValidacion.leer(
            "$encabezado\npac-1001;i10;Enalapril 10 mg;Ninguna conocida;Presión 160/100"
        )

        assertEquals(1, r.filas.size)
        assertTrue(r.rechazadas.isEmpty())
        val fila = r.filas.first()
        assertEquals(2, fila.linea)
        // Código y CIE-10 se normalizan a mayúsculas, como en el registro manual
        assertEquals("PAC-1001", fila.codigo)
        assertEquals("I10", fila.cie10)
        assertEquals(listOf("Ninguna conocida"), fila.alergias)
    }

    @Test
    fun rechazaElArchivoConColumnaDni() {
        val texto = "codigo_anonimizado;dni;cie10;medicamentos;alergias;resultados\nPAC-1;12345678;I10;;;"

        assertEquals("El archivo trae columnas con datos personales: no se carga nada", errorDe(texto))
        // También si la columna lo nombra de otra forma
        assertEquals(
            "El archivo trae columnas con datos personales: no se carga nada",
            errorDe("nombre_completo;cie10;medicamentos;alergias;resultados\nAna;I10;;;")
        )
    }

    @Test
    fun rechazaUnEncabezadoDistinto() {
        assertEquals(
            "El encabezado debe ser: $encabezado",
            errorDe("codigo;cie10;medicamentos;alergias;resultados\nPAC-1001;I10;;;")
        )
        assertEquals("El archivo está vacío", errorDe("# solo un comentario\n\n"))
    }

    @Test
    fun rechazaLaFilaConUnDni() {
        val r = LectorCsvValidacion.leer("$encabezado\nPAC-1001;I10;;;Nota del DNI 45678912\nPAC-1002;I10;;;Normal")

        assertEquals(1, r.filas.size)
        assertEquals(2, r.rechazadas.first().linea)
        assertEquals("Parece contener un DNI", r.rechazadas.first().motivo)
    }

    @Test
    fun rechazaUnaFilaConColumnasDeMas() {
        val r = LectorCsvValidacion.leer("$encabezado\nPAC-1001;I10;;;;extra\nPAC 1002;I10;;;")

        assertEquals(0, r.filas.size)
        assertEquals("Tiene 6 columnas y deben ser 5", r.rechazadas[0].motivo)
        assertEquals("Código anonimizado no válido", r.rechazadas[1].motivo)
    }

    @Test
    fun ignoraComentariosYLineasVacias() {
        val r = LectorCsvValidacion.leer("# Datos simulados\n\n$encabezado\n\n# otra nota\nPAC-1001;I10;;;\n")

        assertEquals(1, r.filas.size)
        // El número de línea es el del archivo, para que el usuario lo encuentre
        assertEquals(6, r.filas.first().linea)
    }

    @Test
    fun aceptaElBomDeExcel() {
        val r = LectorCsvValidacion.leer("﻿$encabezado\r\nPAC-1001;I10;;;\r\n")

        assertEquals(1, r.filas.size)
    }

    @Test
    fun separaVariosValoresConBarra() {
        val fila = LectorCsvValidacion.leer(
            "$encabezado\nPAC-1001;I10;Enalapril 10 mg | Aspirina 100 mg|;;Presión 160/100|Glucosa 90"
        ).filas.first()

        assertEquals(listOf("Enalapril 10 mg", "Aspirina 100 mg"), fila.medicamentos)
        assertTrue(fila.alergias.isEmpty())
        assertEquals(2, fila.resultados.size)
    }

    @Test
    fun elArchivoDeEjemploDelRepositorioSeLeeYTieneSusRechazos() {
        val archivo = listOf(java.io.File("../datos/validacion-ejemplo.csv"), java.io.File("datos/validacion-ejemplo.csv"))
            .firstOrNull { it.exists() } ?: return fail("No se encontró datos/validacion-ejemplo.csv")
        val texto = archivo.readText()

        val r = LectorCsvValidacion.leer(texto)

        assertTrue(texto.startsWith("# Datos simulados"))
        // La del CIE-10 fuera del catálogo pasa la lectura: la rechaza la carga
        assertEquals(9, r.filas.size)
        assertEquals(2, r.rechazadas.size)
    }
}
