package pe.edu.unmsm.nexosalud.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import pe.edu.unmsm.nexosalud.data.importacion.LectorArchivo
import pe.edu.unmsm.nexosalud.data.importacion.LectorArchivoAndroid

// RF17: el lector de archivos elegidos por el usuario
@Module
@InstallIn(SingletonComponent::class)
object ArchivoModule {

    // Entrega el lector de archivos de Android
    @Provides
    fun provideLectorArchivo(@ApplicationContext context: Context): LectorArchivo =
        LectorArchivoAndroid(context)
}
