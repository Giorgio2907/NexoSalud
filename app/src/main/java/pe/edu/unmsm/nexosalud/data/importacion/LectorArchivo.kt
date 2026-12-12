package pe.edu.unmsm.nexosalud.data.importacion

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

// Lee el archivo que eligió el usuario. Es una interfaz para probar la importación sin Android.
fun interface LectorArchivo {
    // Lee el contenido de un archivo como texto
    suspend fun leer(uri: Uri): String
}

// RF17: lee con ContentResolver, en Dispatchers.IO y con un tope de tamaño
class LectorArchivoAndroid(private val context: Context) : LectorArchivo {

    // Lee el archivo con ContentResolver en un hilo de entrada/salida
    override suspend fun leer(uri: Uri): String = withContext(Dispatchers.IO) {
        val entrada = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("No se pudo abrir el archivo")
        entrada.use { flujo ->
            val salida = ByteArrayOutputStream()
            val bloque = ByteArray(8 * 1024)
            while (true) {
                val leidos = flujo.read(bloque)
                if (leidos < 0) break
                salida.write(bloque, 0, leidos)
                require(salida.size() <= MAX_BYTES) { "El archivo supera los 2 MB: divídalo en partes" }
            }
            salida.toString(Charsets.UTF_8.name())
        }
    }

    companion object {
        const val MAX_BYTES = 2 * 1024 * 1024
    }
}
