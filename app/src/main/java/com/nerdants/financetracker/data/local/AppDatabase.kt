// app/src/main/java/com/nerdants/financetracker/data/local/AppDatabase.kt   (NEW)
package com.nerdants.financetracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import com.nerdants.financetracker.data.local.dao.ContactDao
import com.nerdants.financetracker.data.local.dao.HabitDao
import com.nerdants.financetracker.data.local.entity.ContactEntity
import com.nerdants.financetracker.data.local.entity.HabitCompletionEntity
import com.nerdants.financetracker.data.local.entity.HabitEntity

@Database(
    entities = [ContactEntity::class, HabitEntity::class, HabitCompletionEntity::class],
    version = AppDatabase.VERSION,
    exportSchema = true            // schema JSON goes to app/schemas and must be committed (needed for migration tests)
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun contactDao(): ContactDao
    abstract fun habitDao(): HabitDao

    companion object {
        const val VERSION = 1
        const val NAME = "app_local.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .addMigrations(*Migrations.ALL)
                .build()          // no fallbackToDestructiveMigration(): a missing migration must fail loudly, never wipe data

        fun inMemory(context: Context): AppDatabase =
            Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }
}

/**
 * Version 1 is the first Room schema in this app (before this change the app had no local
 * database, only Firestore), so there is nothing to migrate yet and ALL is empty.
 *
 * When an entity changes: raise AppDatabase.VERSION, add a Migration here and register it in ALL,
 * and commit the new exported schema file. Example for a future version 2:
 *
 *   val MIGRATION_1_2 = object : Migration(1, 2) {
 *       override fun migrate(db: SupportSQLiteDatabase) {
 *           db.execSQL("ALTER TABLE contacts ADD COLUMN notes TEXT")     // new nullable column
 *       }
 *   }
 */
object Migrations {
    val ALL: Array<Migration> = emptyArray()
}
