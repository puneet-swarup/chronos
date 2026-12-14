package com.chronos.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Authoritative local store. Schedules are the durable source of truth that the
// reconciler re-arms after reboot (PRD reliability requirement).
@Database(
    entities = [
        ScheduleEntity::class,
        WorkflowEntity::class,
        ExecutionEntity::class,
        AuditEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class ChronosDatabase : RoomDatabase() {
    abstract fun scheduleDao(): ScheduleDao
    abstract fun workflowDao(): WorkflowDao
    abstract fun executionDao(): ExecutionDao
    abstract fun auditDao(): AuditDao

    companion object {

        // Schema 2 adds the action a schedule performs. Written as a real migration
        // rather than a destructive bump: schedules are the whole point of the app,
        // and losing them on upgrade would be exactly the kind of silent failure
        // Chronos is supposed to avoid.
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE schedules ADD COLUMN actionType TEXT NOT NULL DEFAULT 'notification'",
                )
                db.execSQL("ALTER TABLE schedules ADD COLUMN actionParamsJson TEXT")
            }
        }

        @Volatile
        private var instance: ChronosDatabase? = null

        fun get(context: Context): ChronosDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChronosDatabase::class.java,
                    "chronos.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }
}
