package com.boro.notes.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** The schema version this build writes. Bump it with every Migration. */
const val DB_VERSION = 10

/** How many pre-upgrade copies of the database to keep in `filesDir/db-backups`. */
const val DB_BACKUPS_KEPT = 5

@Database(entities = [Note::class, Design::class, Habit::class, HabitCheck::class, Todo::class, Journal::class, JournalPage::class, Wish::class, Project::class, ProjectPhoto::class, Idea::class], version = DB_VERSION, exportSchema = true)
abstract class NoteDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun designDao(): DesignDao
    abstract fun taskDao(): TaskDao
    abstract fun journalDao(): JournalDao
    abstract fun projectDao(): ProjectDao
    abstract fun ideaDao(): IdeaDao

    companion object {
        /** Checkpoint 2 added designs (garment sketches). */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `designs` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`stage` TEXT NOT NULL, " +
                        "`noteId` INTEGER, " +
                        "`shapes` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL)"
                )
            }
        }

        /** Checkpoint 4 added formatted note content. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `content` TEXT")
            }
        }

        /** Tasks: weekly punch cards (habits + daily punches) and the to-do list. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `habits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `color` INTEGER NOT NULL, `target` INTEGER NOT NULL, " +
                        "`position` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `habit_checks` (`habitId` INTEGER NOT NULL, `day` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`habitId`, `day`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `todos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`text` TEXT NOT NULL, `done` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, `doneAt` INTEGER)"
                )
            }
        }

        /** Journals and pages, and a Trash (deletedAt) for notes and designs. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `deletedAt` INTEGER")
                db.execSQL("ALTER TABLE `designs` ADD COLUMN `deletedAt` INTEGER")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `journals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, `color` INTEGER NOT NULL, `pattern` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `journal_pages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`journalId` INTEGER NOT NULL, `day` INTEGER NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, " +
                        "`content` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER)"
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `journal_pages` ADD COLUMN `chapter` TEXT")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `journals` ADD COLUMN `paper` TEXT")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `wishes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `price` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, `boughtAt` INTEGER)"
                )
            }
        }

        /** The Designs tab's Projects (with dated photos) and the Sketch board's ideas. */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `projects` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `step` TEXT NOT NULL, `cover` TEXT, `notes` TEXT NOT NULL, " +
                        "`todos` TEXT NOT NULL, `materials` TEXT NOT NULL, `links` TEXT NOT NULL, `parentId` INTEGER, " +
                        "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `project_photos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`projectId` INTEGER NOT NULL, `file` TEXT NOT NULL, `caption` TEXT NOT NULL, " +
                        "`pins` TEXT NOT NULL, `marks` TEXT NOT NULL, `takenAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ideas` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`kind` TEXT NOT NULL, `title` TEXT NOT NULL, `note` TEXT NOT NULL, `collection` TEXT, " +
                        "`content` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER)"
                )
            }
        }

        /** Books keep an outline: page order, chapters, sub-headings and front pages. */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `journals` ADD COLUMN `outline` TEXT")
            }
        }

        /**
         * Opens the database. Never add fallbackToDestructiveMigration (or its OnDowngrade form):
         * people have real notes on their phone, and a wiped database can't be brought back.
         * Callers check [storedVersion] against [DB_VERSION] first, so a build older than the
         * data never opens it (Room would crash on a downgrade).
         */
        fun create(context: Context, name: String = "boro-notes.db"): NoteDatabase {
            val stored = storedVersion(context, name)
            check(stored <= DB_VERSION) { "Database is version $stored, this build only knows $DB_VERSION" }
            if (stored in 1 until DB_VERSION) backup(context, name, stored)
            return Room.databaseBuilder(context, NoteDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                .build()
        }

        /** The schema version of the database on disk, read only (0 when there's none yet). */
        fun storedVersion(context: Context, name: String = "boro-notes.db"): Int {
            val file = context.getDatabasePath(name)
            if (!file.exists()) return 0
            return runCatching {
                android.database.sqlite.SQLiteDatabase.openDatabase(file.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY)
                    .use { it.version }
            }.getOrDefault(0)
        }

        /**
         * Copies the database (with its WAL and SHM files) into `filesDir/db-backups` before a
         * migration runs, so an upgrade that goes wrong can be undone. Nothing has the file open
         * yet, so the three files are a consistent snapshot. Keeps the newest [DB_BACKUPS_KEPT].
         */
        fun backup(context: Context, name: String, version: Int) {
            runCatching {
                val dir = java.io.File(context.filesDir, "db-backups").apply { mkdirs() }
                val stamp = System.currentTimeMillis()
                val db = context.getDatabasePath(name)
                for (suffix in listOf("", "-wal", "-shm")) {
                    val src = java.io.File(db.path + suffix)
                    if (src.exists()) src.copyTo(java.io.File(dir, "$name.v$version.$stamp$suffix"), overwrite = true)
                }
                dir.listFiles { f -> f.name.startsWith("$name.v") && !f.name.endsWith("-wal") && !f.name.endsWith("-shm") }
                    ?.sortedByDescending { it.lastModified() }
                    ?.drop(DB_BACKUPS_KEPT)
                    ?.forEach { old -> listOf("", "-wal", "-shm").forEach { java.io.File(old.path + it).delete() } }
            }
        }
    }
}
