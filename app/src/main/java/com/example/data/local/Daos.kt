package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class UpazilaUnionPair(
    val upazila: String,
    val union: String,
)

@Dao
interface VoterDao {
    @Query("SELECT COUNT(*) FROM voters WHERE district = :district")
    suspend fun getDistrictVoterCount(district: String): Int

    @Query("SELECT COUNT(*) FROM voters WHERE district = :district AND (`union` LIKE '%' || :unionClean || '%' OR address LIKE '%' || :unionClean || '%')")
    suspend fun countMatchingUnionRecords(district: String, unionClean: String): Int

    @Query("SELECT COUNT(*) FROM voters")
    suspend fun getTotalVoterCount(): Int

    @Query("SELECT COUNT(*) FROM voters")
    fun observeTotalVoterCount(): Flow<Int>

    @Query("SELECT DISTINCT district FROM voters")
    fun observeCachedDistricts(): Flow<List<String>>

    @Query("SELECT DISTINCT district FROM voters")
    suspend fun getCachedDistrictNames(): List<String>

    @Query("SELECT DISTINCT upazila, `union` FROM voters WHERE district = :district AND upazila != ''")
    suspend fun getDistrictUpazilaUnions(district: String): List<UpazilaUnionPair>

    @Query("SELECT DISTINCT upazila, `union` FROM voters WHERE upazila != ''")
    suspend fun getAllUpazilaUnions(): List<UpazilaUnionPair>

    @Query(
        """
        SELECT * FROM voters
        WHERE (:district = '' OR district = :district)
          AND (:gender = '' OR gender = :gender)
          AND (:ward = '' OR ward LIKE '%' || :ward || '%')
          AND (:voterNo = '' OR voterNo LIKE '%' || :voterNo || '%')
          AND (:dob = '' OR dob LIKE '%' || :dob || '%' OR birthYear LIKE '%' || :dob || '%')
          AND (:upazila = '' OR upazila LIKE '%' || :upazila || '%')
          AND (:unionName = '' OR `union` LIKE '%' || :unionName || '%')
          AND (:area = '' OR village LIKE '%' || :area || '%' OR address LIKE '%' || :area || '%')
          AND (:nameQ = '' OR name LIKE '%' || :nameQ || '%' OR nameEn LIKE '%' || :nameQ || '%')
          AND (:fatherQ = '' OR father LIKE '%' || :fatherQ || '%' OR fatherEn LIKE '%' || :fatherQ || '%')
          AND (:motherQ = '' OR mother LIKE '%' || :motherQ || '%' OR motherEn LIKE '%' || :motherQ || '%')
        LIMIT :limit
        """,
    )
    suspend fun queryCandidates(
        district: String,
        upazila: String,
        unionName: String,
        gender: String,
        ward: String,
        voterNo: String,
        dob: String,
        area: String,
        nameQ: String,
        fatherQ: String,
        motherQ: String,
        limit: Int = 2000,
    ): List<VoterEntity>

    @Query(
        """
        SELECT * FROM voters
        WHERE (:district = '' OR district = :district)
          AND (:gender = '' OR gender = :gender)
          AND (:ward = '' OR ward LIKE '%' || :ward || '%')
          AND (:voterNo = '' OR voterNo LIKE '%' || :voterNo || '%')
          AND (:dob = '' OR dob LIKE '%' || :dob || '%' OR birthYear LIKE '%' || :dob || '%')
          AND (:upazila = '' OR upazila LIKE '%' || :upazila || '%')
          AND (:unionName = '' OR `union` LIKE '%' || :unionName || '%')
          AND (:area = '' OR village LIKE '%' || :area || '%' OR address LIKE '%' || :area || '%')
        LIMIT :limit
        """,
    )
    suspend fun queryFallbackCandidates(
        district: String,
        upazila: String,
        unionName: String,
        gender: String,
        ward: String,
        voterNo: String,
        dob: String,
        area: String,
        limit: Int = 1200,
    ): List<VoterEntity>

    @Query(
        """
        SELECT * FROM voters
        WHERE uniqueKey != :excludeKey
          AND (:district = '' OR district = :district)
          AND (
              (:father != '' AND (father = :father OR name = :father))
              OR (:mother != '' AND (mother = :mother OR name = :mother))
              OR (:name != '' AND (father = :name OR mother = :name))
              OR (:addr != '' AND address = :addr)
          )
        LIMIT :limit
        """,
    )
    suspend fun findFamilyCandidates(
        district: String,
        addr: String,
        father: String,
        mother: String,
        name: String,
        excludeKey: String,
        limit: Int = 60,
    ): List<VoterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoters(voters: List<VoterEntity>)

    @Query("DELETE FROM voters WHERE district = :district")
    suspend fun deleteByDistrict(district: String)
}

@Dao
interface ManifestDao {
    @Query("SELECT * FROM district_manifests ORDER BY lastSyncedAt DESC")
    fun observeAllManifests(): Flow<List<DistrictManifestEntity>>

    @Query("SELECT * FROM district_manifests")
    suspend fun getAllManifests(): List<DistrictManifestEntity>

    @Query("SELECT * FROM district_manifests WHERE district = :district LIMIT 1")
    suspend fun getManifest(district: String): DistrictManifestEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertManifest(manifest: DistrictManifestEntity)
}

@Dao
interface ErrorLogDao {
    @Query("SELECT * FROM load_error_logs ORDER BY timestamp DESC LIMIT 250")
    fun observeRecentErrors(): Flow<List<LoadErrorLogEntity>>

    @Query("SELECT * FROM load_error_logs WHERE district = :district ORDER BY timestamp DESC")
    suspend fun getErrorsForDistrict(district: String): List<LoadErrorLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertErrors(logs: List<LoadErrorLogEntity>)

    @Query("DELETE FROM load_error_logs WHERE district = :district")
    suspend fun clearDistrictErrors(district: String)

    @Query("DELETE FROM load_error_logs")
    suspend fun clearAllErrors()
}

@Dao
interface SavedVoterDao {
    @Query("SELECT * FROM saved_voters ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<SavedVoterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(entity: SavedVoterEntity)

    @Query("DELETE FROM saved_voters WHERE uniqueKey = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface CandidateDao {
    @Query("SELECT * FROM candidates ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CandidateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CandidateEntity)

    @Query("DELETE FROM candidates WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT 25")
    fun observeAll(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SearchHistoryEntity)

    @Query(
        "DELETE FROM search_history WHERE district = :district AND name = :name AND father = :father AND voterNo = :voterNo",
    )
    suspend fun deleteDuplicate(district: String, name: String, father: String, voterNo: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT value FROM app_settings WHERE `key` = :key LIMIT 1")
    suspend fun get(key: String): String?

    @Query("SELECT * FROM app_settings")
    fun observeAll(): Flow<List<AppSettingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: AppSettingEntity)
}
