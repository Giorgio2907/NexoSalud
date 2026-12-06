package pe.edu.unmsm.nexosalud.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import pe.edu.unmsm.nexosalud.data.local.AppDatabase
import pe.edu.unmsm.nexosalud.data.local.AutorizacionDao
import pe.edu.unmsm.nexosalud.data.local.ContrarreferenciaDao
import pe.edu.unmsm.nexosalud.data.local.MedicionProcesoDao
import pe.edu.unmsm.nexosalud.data.local.RegistroAuditoriaDao
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Dao
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoDao
import pe.edu.unmsm.nexosalud.data.local.PacienteDao
import javax.inject.Singleton
import pe.edu.unmsm.nexosalud.data.local.UsuarioDao
import pe.edu.unmsm.nexosalud.data.local.ResumenClinicoDao
import pe.edu.unmsm.nexosalud.data.local.ReferenciaDao

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "nexosalud.db")
            // Sin migración destructiva: desde la versión 3 los cambios de esquema
            // se hacen con migraciones que conservan los datos
            .build()

    @Provides
    fun providePacienteDao(db: AppDatabase): PacienteDao = db.pacienteDao()

    @Provides
    fun provideEstablecimientoDao(db: AppDatabase): EstablecimientoDao = db.establecimientoDao()

    @Provides
    fun provideDiagnosticoDao(db: AppDatabase): DiagnosticoCie10Dao = db.diagnosticoCie10Dao()

    @Provides
    fun provideUsuarioDao(db: AppDatabase): UsuarioDao = db.usuarioDao()

    @Provides
    fun provideResumenClinicoDao(db: AppDatabase): ResumenClinicoDao = db.resumenClinicoDao()
    @Provides
    fun provideReferenciaDao(db: AppDatabase): ReferenciaDao = db.referenciaDao()

    @Provides
    fun provideAutorizacionDao(db: AppDatabase): AutorizacionDao = db.autorizacionDao()

    @Provides
    fun provideRegistroAuditoriaDao(db: AppDatabase): RegistroAuditoriaDao = db.registroAuditoriaDao()

    @Provides
    fun provideContrarreferenciaDao(db: AppDatabase): ContrarreferenciaDao = db.contrarreferenciaDao()

    @Provides
    fun provideMedicionProcesoDao(db: AppDatabase): MedicionProcesoDao = db.medicionProcesoDao()
}