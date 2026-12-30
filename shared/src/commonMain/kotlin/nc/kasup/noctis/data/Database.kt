package nc.kasup.noctis.data

import androidx.room.ConstructedBy
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Upsert
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json

class Converters {
    @TypeConverter fun stringsToText(v: List<String>): String = Json.encodeToString(v)
    @TypeConverter fun textToStrings(v: String): List<String> = Json.decodeFromString(v)
    @TypeConverter fun answersToText(v: List<Answer>): String = Json.encodeToString(v)
    @TypeConverter fun textToAnswers(v: String): List<Answer> = Json.decodeFromString(v)
}

@Dao
interface NoctisDao {
    @Query("SELECT * FROM dreams ORDER BY night DESC, createdAt ASC")
    fun dreams(): Flow<List<Dream>>

    @Query("SELECT * FROM dreams WHERE id = :id")
    suspend fun dream(id: Long): Dream?

    @Insert suspend fun insertDream(d: Dream): Long
    @Upsert suspend fun upsertDream(d: Dream): Long

    @Query("DELETE FROM dreams WHERE id = :id")
    suspend fun deleteDream(id: Long)

    @Query("SELECT * FROM nights ORDER BY night DESC")
    fun nights(): Flow<List<NightEntry>>

    @Query("SELECT * FROM nights WHERE night = :night")
    suspend fun night(night: String): NightEntry?

    @Upsert suspend fun upsertNight(n: NightEntry)

    @Query("DELETE FROM nights WHERE night = :night")
    suspend fun deleteNight(night: String)

    @Query("SELECT * FROM practices ORDER BY at DESC")
    fun practices(): Flow<List<Practice>>

    @Query("SELECT * FROM practices WHERE id = :id")
    suspend fun practice(id: Long): Practice?

    @Insert suspend fun insertPractice(p: Practice): Long
    @Upsert suspend fun upsertPractice(p: Practice)

    @Query("DELETE FROM practices WHERE id = :id")
    suspend fun deletePractice(id: Long)

    @Query("SELECT value FROM settings WHERE `key` = :key")
    suspend fun setting(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setSetting(s: Setting)

    @Query("SELECT * FROM dreams ORDER BY id") suspend fun allDreams(): List<Dream>
    @Query("SELECT * FROM nights ORDER BY night") suspend fun allNights(): List<NightEntry>
    @Query("SELECT * FROM practices ORDER BY id") suspend fun allPractices(): List<Practice>

    /** Tout ou rien : un import interrompu ne laisse pas un journal à moitié rempli. */
    @Transaction
    suspend fun merge(dreams: List<Dream>, nights: List<NightEntry>, practices: List<Practice>) {
        dreams.forEach { insertDream(it) }
        nights.forEach { upsertNight(it) }
        practices.forEach { insertPractice(it) }
    }
}

@Database(entities = [Dream::class, NightEntry::class, Practice::class, Setting::class], version = 1)
@TypeConverters(Converters::class)
@ConstructedBy(NoctisDatabaseConstructor::class)
abstract class NoctisDatabase : RoomDatabase() {
    abstract fun dao(): NoctisDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT", "KotlinNoActualForExpect")
expect object NoctisDatabaseConstructor : RoomDatabaseConstructor<NoctisDatabase> {
    override fun initialize(): NoctisDatabase
}

fun RoomDatabase.Builder<NoctisDatabase>.open(io: CoroutineDispatcher): NoctisDatabase =
    setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(io).build()
