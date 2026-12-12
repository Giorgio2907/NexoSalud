package pe.edu.unmsm.nexosalud.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        EstablecimientoEntity::class,
        PacienteEntity::class,
        DiagnosticoCie10Entity::class,
        UsuarioEntity::class,
        ResumenClinicoEntity::class,
        ItemClinicoEntity::class,
        ReferenciaEntity::class,
        AutorizacionEntity::class,
        RegistroAuditoriaEntity::class,
        ContrarreferenciaEntity::class,
        MedicionProcesoEntity::class
    ],
    version = 5,
    autoMigrations = [
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5)
    ],
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    // Acceso a la tabla establecimiento
    abstract fun establecimientoDao(): EstablecimientoDao
    // Acceso a la tabla paciente
    abstract fun pacienteDao(): PacienteDao
    // Acceso a la tabla diagnostico_cie10
    abstract fun diagnosticoCie10Dao(): DiagnosticoCie10Dao
    // Acceso a la tabla usuario
    abstract fun usuarioDao(): UsuarioDao
    // Acceso a resumen_clinico e item_clinico
    abstract fun resumenClinicoDao(): ResumenClinicoDao
    // Acceso a la tabla referencia
    abstract fun referenciaDao(): ReferenciaDao
    // Acceso a la tabla autorizacion
    abstract fun autorizacionDao(): AutorizacionDao
    // Acceso a la tabla registro_auditoria
    abstract fun registroAuditoriaDao(): RegistroAuditoriaDao
    // Acceso a la tabla contrarreferencia
    abstract fun contrarreferenciaDao(): ContrarreferenciaDao
    // Acceso a la tabla medicion_proceso
    abstract fun medicionProcesoDao(): MedicionProcesoDao
}