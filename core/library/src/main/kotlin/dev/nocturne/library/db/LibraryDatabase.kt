package dev.nocturne.library.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TrackEntity::class, QueueItemEntity::class, PlaybackStateEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class LibraryDatabase : RoomDatabase() {
    abstract fun dao(): LibraryDao

    companion object {
        @Volatile private var instance: LibraryDatabase? = null

        /** v1 -> v2: queue persistence tables (spec-queue §3). */
        private val MIGRATION_1_2: Migration =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `queue_items` " +
                            "(`position` INTEGER NOT NULL, `trackId` INTEGER NOT NULL, PRIMARY KEY(`position`))",
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_queue_items_trackId` ON `queue_items` (`trackId`)")
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `playback_state` " +
                            "(`id` INTEGER NOT NULL, `currentIndex` INTEGER NOT NULL, " +
                            "`repeatMode` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                    )
                }
            }

        fun getInstance(context: Context): LibraryDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LibraryDatabase::class.java,
                    "nocturne-library.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
