package dev.nocturne.library.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TrackEntity::class, QueueItemEntity::class, PlaybackStateEntity::class, PlayEntity::class],
    version = 6,
    exportSchema = true,
)
abstract class LibraryDatabase : RoomDatabase() {
    abstract fun dao(): LibraryDao

    abstract fun plays(): PlayDao

    companion object {
        @Volatile private var instance: LibraryDatabase? = null

        private const val WITH_PLAYS = 3
        private const val WITH_DISC_NAMES = 4
        private const val WITH_ARRIVALS = 5
        private const val WITH_BAND_MEMBERS = 6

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

        /** v2 -> v3: the play history. */
        private val MIGRATION_2_3: Migration =
            object : Migration(2, WITH_PLAYS) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `plays` (`path` TEXT NOT NULL, `count` INTEGER NOT NULL, " +
                            "`lastPlayedMs` INTEGER NOT NULL, PRIMARY KEY(`path`))",
                    )
                }
            }

        /** v3 -> v4: a disc's own title. */
        private val MIGRATION_3_4: Migration =
            object : Migration(WITH_PLAYS, WITH_DISC_NAMES) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE `tracks` ADD COLUMN `discName` TEXT")
                }
            }

        /** v4 -> v5: when a song arrived, apart from when its file last changed. */
        private val MIGRATION_4_5: Migration =
            object : Migration(WITH_DISC_NAMES, WITH_ARRIVALS) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE `tracks` ADD COLUMN `addedMs` INTEGER")
                }
            }

        /** v5 -> v6: who is in a band, as the file's tag says. */
        private val MIGRATION_5_6: Migration =
            object : Migration(WITH_ARRIVALS, WITH_BAND_MEMBERS) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE `tracks` ADD COLUMN `bandMembers` TEXT")
                }
            }

        fun getInstance(context: Context): LibraryDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LibraryDatabase::class.java,
                    "nocturne-library.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                    .also { instance = it }
            }
    }
}
