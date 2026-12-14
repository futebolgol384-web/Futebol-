package com.example.persistence

import android.content.Context
import androidx.room.*
import com.example.career.ManagerCareerState
import com.example.career.PlayerCareerState
import com.example.model.Club
import com.example.model.ControlSettings
import com.example.model.MatchSettings
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "vnx_game_save")
data class GameSaveEntity(
    @PrimaryKey val id: Int = 1,
    val clubsJson: String? = null,
    val playerCareerJson: String? = null,
    val managerCareerJson: String? = null,
    val controlSettingsJson: String? = null,
    val matchSettingsJson: String? = null,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface GameSaveDao {
    @Query("SELECT * FROM vnx_game_save WHERE id = 1")
    fun observeSave(): Flow<GameSaveEntity?>

    @Query("SELECT * FROM vnx_game_save WHERE id = 1")
    suspend fun getSaveOnce(): GameSaveEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSave(entity: GameSaveEntity)
}

@Database(entities = [GameSaveEntity::class], version = 1, exportSchema = false)
abstract class VnxAppDatabase : RoomDatabase() {
    abstract fun gameSaveDao(): GameSaveDao

    companion object {
        @Volatile
        private var INSTANCE: VnxAppDatabase? = null

        fun getInstance(context: Context): VnxAppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VnxAppDatabase::class.java,
                    "vnx_soccer_offline.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class VnxRepository(private val dao: GameSaveDao) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val clubsType = Types.newParameterizedType(List::class.java, Club::class.java)
    private val clubsAdapter = moshi.adapter<List<Club>>(clubsType)
    private val playerCareerAdapter = moshi.adapter(PlayerCareerState::class.java)
    private val managerCareerAdapter = moshi.adapter(ManagerCareerState::class.java)
    private val controlAdapter = moshi.adapter(ControlSettings::class.java)
    private val matchSettingsAdapter = moshi.adapter(MatchSettings::class.java)

    val saveFlow: Flow<GameSaveEntity?> = dao.observeSave()

    suspend fun loadOnce(): GameSaveEntity? = dao.getSaveOnce()

    fun decodeClubs(json: String?): List<Club>? =
        json?.let { runCatching { clubsAdapter.fromJson(it) }.getOrNull() }

    fun decodePlayerCareer(json: String?): PlayerCareerState? =
        json?.let { runCatching { playerCareerAdapter.fromJson(it) }.getOrNull() }

    fun decodeManagerCareer(json: String?): ManagerCareerState? =
        json?.let { runCatching { managerCareerAdapter.fromJson(it) }.getOrNull() }

    fun decodeControlSettings(json: String?): ControlSettings? =
        json?.let { runCatching { controlAdapter.fromJson(it) }.getOrNull() }

    fun decodeMatchSettings(json: String?): MatchSettings? =
        json?.let { runCatching { matchSettingsAdapter.fromJson(it) }.getOrNull() }

    suspend fun saveAll(
        clubs: List<Club>,
        playerCareer: PlayerCareerState?,
        managerCareer: ManagerCareerState?,
        controlSettings: ControlSettings,
        matchSettings: MatchSettings
    ) {
        val entity = GameSaveEntity(
            id = 1,
            clubsJson = clubsAdapter.toJson(clubs),
            playerCareerJson = playerCareer?.let { playerCareerAdapter.toJson(it) },
            managerCareerJson = managerCareer?.let { managerCareerAdapter.toJson(it) },
            controlSettingsJson = controlAdapter.toJson(controlSettings),
            matchSettingsJson = matchSettingsAdapter.toJson(matchSettings),
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertSave(entity)
    }
}
