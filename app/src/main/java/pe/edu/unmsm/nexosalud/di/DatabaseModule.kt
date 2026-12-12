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

    // Crea la base de datos Room de la app con sus migraciones
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "nexosalud.db")
            // Sin migración destructiva: desde la versión 3 los cambios de esquema
            // se hacen con migraciones que conservan los datos
            .build()

    // Entrega el DAO de pacientes
    @Provides
    fun providePacienteDao(db: AppDatabase): PacienteDao = db.pacienteDao()

    // Entrega el DAO de establecimientos
    @Provides
    fun provideEstablecimientoDao(db: AppDatabase): EstablecimientoDao = db.establecimientoDao()

    // Entrega el DAO del catálogo CIE-10
    @Provides
    fun provideDiagnosticoDao(db: AppDatabase): DiagnosticoCie10Dao = db.diagnosticoCie10Dao()

    // Entrega el DAO de usuarios
    @Provides
    fun provideUsuarioDao(db: AppDatabase): UsuarioDao = db.usuarioDao()

    // Entrega el DAO de resúmenes clínicos
    @Provides
    fun provideResumenClinicoDao(db: AppDatabase): ResumenClinicoDao = db.resumenClinicoDao()
    // Entrega el DAO de referencias
    @Provides
    fun provideReferenciaDao(db: AppDatabase): ReferenciaDao = db.referenciaDao()

    // Entrega el DAO de autorizaciones
    @Provides
    fun provideAutorizacionDao(db: AppDatabase): AutorizacionDao = db.autorizacionDao()

    // Entrega el DAO de la auditoría
    @Provides
    fun provideRegistroAuditoriaDao(db: AppDatabase): RegistroAuditoriaDao = db.registroAuditoriaDao()

    // Entrega el DAO de contrarreferencias
    @Provides
    fun provideContrarreferenciaDao(db: AppDatabase): ContrarreferenciaDao = db.contrarreferenciaDao()

    // Entrega el DAO de mediciones del panel
    @Provides
    fun provideMedicionProcesoDao(db: AppDatabase): MedicionProcesoDao = db.medicionProcesoDao()
}