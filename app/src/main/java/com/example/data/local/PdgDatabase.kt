package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "career_profile")
data class CareerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val credits: Int = 1500,
    val selectedVehicleId: String = "mid_engine_supercar",
    val totalDistanceMeters: Float = 0f,
    val totalDriftScore: Int = 0,
    val missionsCompleted: Int = 0,
    val storyNextMissionNumber: Int = 1,
    val completedStoryIdsCsv: String = "",
    val storyFlagsCsv: String = "",
    val playerMaxHealth: Float = 100f,
    val staminaLevel: Int = 1,
    val armorLevel: Int = 1,
    val jammerLevel: Int = 1,
    val activeOutfitId: String = "tanzania_pride",
    val customWaypointX: Float? = null,
    val customWaypointZ: Float? = null
)

@Entity(tableName = "vehicle_unlocks")
data class VehicleUnlockEntity(
    @PrimaryKey val vehicleId: String,
    val unlocked: Boolean,
    val engineLevel: Int = 1,
    val nitroLevel: Int = 1,
    val handlingLevel: Int = 1,
    val brakingLevel: Int = 1,
    val paintColorId: String = "",
    val paintFinishId: String = "GLOSS"
)

@Entity(tableName = "mission_records")
data class MissionRecordEntity(
    @PrimaryKey val missionId: String,
    val bestTimeSec: Float?,
    val bestScore: Int,
    val bestMedalRank: Int, // 0=None, 1=Bronze, 2=Silver, 3=Gold
    val rewardClaimedRank: Int = 0
)

@Dao
interface PdgDao {
    @Query("SELECT * FROM career_profile WHERE id = 1")
    fun observeProfile(): Flow<CareerProfileEntity?>

    @Query("SELECT * FROM career_profile WHERE id = 1")
    suspend fun getProfileOnce(): CareerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: CareerProfileEntity)

    @Query("SELECT * FROM vehicle_unlocks")
    fun observeVehicles(): Flow<List<VehicleUnlockEntity>>

    @Query("SELECT * FROM vehicle_unlocks WHERE vehicleId = :vehicleId")
    suspend fun getVehicleOnce(vehicleId: String): VehicleUnlockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVehicle(vehicle: VehicleUnlockEntity)

    @Query("DELETE FROM vehicle_unlocks")
    suspend fun clearAllVehicles()

    @Query("SELECT * FROM mission_records")
    fun observeMissionRecords(): Flow<List<MissionRecordEntity>>

    @Query("SELECT * FROM mission_records WHERE missionId = :missionId")
    suspend fun getMissionRecordOnce(missionId: String): MissionRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMissionRecord(record: MissionRecordEntity)

    @Query("DELETE FROM mission_records")
    suspend fun clearAllMissionRecords()
}

@Database(
    entities = [CareerProfileEntity::class, VehicleUnlockEntity::class, MissionRecordEntity::class],
    version = 4,
    exportSchema = false
)
abstract class PdgDatabase : RoomDatabase() {
    abstract fun pdgDao(): PdgDao

    companion object {
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE vehicle_unlocks ADD COLUMN paintColorId TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE vehicle_unlocks ADD COLUMN paintFinishId TEXT NOT NULL DEFAULT 'GLOSS'"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE career_profile ADD COLUMN storyNextMissionNumber INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE career_profile ADD COLUMN completedStoryIdsCsv TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE career_profile ADD COLUMN storyFlagsCsv TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE career_profile ADD COLUMN playerMaxHealth REAL NOT NULL DEFAULT 100.0"
                )
                db.execSQL(
                    "ALTER TABLE career_profile ADD COLUMN staminaLevel INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE career_profile ADD COLUMN armorLevel INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE career_profile ADD COLUMN jammerLevel INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE career_profile ADD COLUMN activeOutfitId TEXT NOT NULL DEFAULT 'tanzania_pride'"
                )
                db.execSQL(
                    "ALTER TABLE career_profile ADD COLUMN customWaypointX REAL"
                )
                db.execSQL(
                    "ALTER TABLE career_profile ADD COLUMN customWaypointZ REAL"
                )
            }
        }

        @Volatile
        private var INSTANCE: PdgDatabase? = null

        fun getInstance(context: Context): PdgDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PdgDatabase::class.java,
                    "pdg_career.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
