package com.example.data.repository

import android.content.Context
import com.example.data.bangladesh.BangladeshData
import com.example.data.bangladesh.BanglaUtils
import com.example.data.local.AppDatabase
import com.example.data.local.AppSettingEntity
import com.example.data.local.CandidateEntity
import com.example.data.local.DistrictManifestEntity
import com.example.data.local.LoadErrorLogEntity
import com.example.data.local.SavedVoterEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.VoterEntity
import com.example.data.model.CandidateProfile
import com.example.data.model.DistrictManifestSummary
import com.example.data.model.LoadErrorEntry
import com.example.data.model.LoaderConfig
import com.example.data.model.LoaderProgress
import com.example.data.model.SearchFilter
import com.example.data.model.SearchHistoryEntry
import com.example.data.model.SearchResultItem
import com.example.data.model.UnionLoadState
import com.example.data.model.UserProfile
import com.example.data.model.VerificationStatus
import com.example.data.model.VoterRecord
import com.example.data.remote.VoterNetworkLoader
import com.example.domain.VoterSearchEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class VoterRepository(context: Context) {
    private val db = AppDatabase.getInstance(context)
    private val voterDao = db.voterDao()
    private val manifestDao = db.manifestDao()
    private val errorLogDao = db.errorLogDao()
    private val savedVoterDao = db.savedVoterDao()
    private val candidateDao = db.candidateDao()
    private val historyDao = db.searchHistoryDao()
    private val settingsDao = db.settingsDao()

    val networkLoader = VoterNetworkLoader(context)

    val savedVoters: Flow<List<VoterRecord>> =
        savedVoterDao.observeAll().map { list -> list.map { it.toDomain() } }

    val candidates: Flow<List<CandidateProfile>> =
        candidateDao.observeAll().map { list -> list.map { it.toDomain() } }

    val searchHistory: Flow<List<SearchHistoryEntry>> =
        historyDao.observeAll().map { list -> list.map { it.toDomain() } }

    val allManifests: Flow<List<DistrictManifestSummary>> =
        manifestDao.observeAllManifests().map { list -> list.map { it.toDomain() } }

    val recentErrors: Flow<List<LoadErrorEntry>> =
        errorLogDao.observeRecentErrors().map { list -> list.map { it.toDomain() } }

    val cachedDistrictNames: Flow<List<String>> = voterDao.observeCachedDistricts()

    val totalCachedVoters: Flow<Int> = voterDao.observeTotalVoterCount()

    suspend fun loadUnions(): Pair<Map<String, Map<String, List<String>>>, UnionLoadState> =
        withContext(Dispatchers.IO) {
            val result = networkLoader.loadUnionsWithDiagnostics()
            errorLogDao.clearDistrictErrors("ALL")
            if (result.errors.isNotEmpty()) {
                errorLogDao.insertErrors(result.errors.map { LoadErrorLogEntity.fromDomain(it) })
            }
            result.unions to result.state
        }

    /**
     * Reads only lightweight metadata (count, manifest, distinct upazilas/unions) — zero OOM risk.
     */
    suspend fun getDistrictCacheSummary(district: String): DistrictCacheSummary =
        withContext(Dispatchers.IO) {
            val count = voterDao.getDistrictVoterCount(district)
            val manifest = manifestDao.getManifest(district)?.toDomain()
            val upMap = mutableMapOf<String, MutableSet<String>>()
            if (count > 0) {
                voterDao.getDistrictUpazilaUnions(district).forEach { pair ->
                    val set = upMap.getOrPut(pair.upazila.trim()) { mutableSetOf() }
                    if (pair.union.isNotBlank()) set.add(pair.union.trim())
                }
            }
            DistrictCacheSummary(
                recordCount = count,
                upazilaUnions = upMap,
                manifest = manifest,
            )
        }

    suspend fun getAllCacheSummary(): MergedCacheSummary = withContext(Dispatchers.IO) {
        val count = voterDao.getTotalVoterCount()
        val districts = voterDao.getCachedDistrictNames()
        val upMap = mutableMapOf<String, MutableSet<String>>()
        if (count > 0) {
            voterDao.getAllUpazilaUnions().forEach { pair ->
                val set = upMap.getOrPut(pair.upazila.trim()) { mutableSetOf() }
                if (pair.union.isNotBlank()) set.add(pair.union.trim())
            }
        }
        MergedCacheSummary(
            totalRecords = count,
            upazilaUnions = upMap,
            cachedDistricts = districts,
        )
    }

    /**
     * Streams every decoded chunk directly into Room DB (400-row batches) and releases memory immediately.
     */
    suspend fun syncDistrictFromNetwork(
        district: String,
        division: String,
        onProgress: (LoaderProgress) -> Unit = {},
    ): VoterNetworkLoader.DistrictSyncReport = withContext(Dispatchers.IO) {
        val report = networkLoader.loadDistrictAggregatedStreaming(
            districtBn = district,
            divisionBn = division,
            onChunkRecords = { records ->
                val entities = records.map { VoterEntity.fromDomain(it, districtFallback = district) }
                entities.chunked(800).forEach { chunk -> voterDao.insertVoters(chunk) }
            },
            getCurrentDbCount = { voterDao.getDistrictVoterCount(district) },
            onProgress = onProgress,
        )
        manifestDao.upsertManifest(DistrictManifestEntity.fromDomain(report.manifestSummary))
        if (report.uniqueRecordsInDb > 0) {
            settingsDao.put(AppSettingEntity("synced_district|${BanglaUtils.normPlace(district)}", report.uniqueRecordsInDb.toString()))
        }
        errorLogDao.clearDistrictErrors(district)
        if (report.errors.isNotEmpty()) {
            errorLogDao.insertErrors(report.errors.map { LoadErrorLogEntity.fromDomain(it) })
        }
        report
    }

    private fun unionSettingsKey(district: String, upazila: String, union: String): String =
        "synced_union|${BanglaUtils.normPlace(district)}|${BanglaUtils.normPlace(upazila)}|${BanglaUtils.normPlace(union)}"

    suspend fun getUnionCacheSummary(district: String, upazila: String, union: String): UnionCacheSummary =
        withContext(Dispatchers.IO) {
            val unionClean = BanglaUtils.normPlace(union)
            val districtSynced = settingsDao.get("synced_district|${BanglaUtils.normPlace(district)}") != null
            val unionFlag = settingsDao.get(unionSettingsKey(district, upazila, union))
            val unionCount = if (unionClean.isNotEmpty()) voterDao.countMatchingUnionRecords(district, unionClean) else 0
            val districtCount = voterDao.getDistrictVoterCount(district)
            val manifest = manifestDao.getManifest(district)?.toDomain()
            val isReady = unionFlag != null || (districtSynced && districtCount > 0) || unionCount > 0
            UnionCacheSummary(
                isCached = isReady,
                unionRecordCount = unionCount,
                districtRecordCount = districtCount,
                usedUnionShard = unionFlag == "shard",
                manifest = manifest,
            )
        }

    suspend fun syncUnionFromNetwork(
        district: String,
        division: String,
        upazila: String,
        union: String,
        onProgress: (LoaderProgress) -> Unit = {},
    ): VoterNetworkLoader.UnionSyncReport = withContext(Dispatchers.IO) {
        val unionClean = BanglaUtils.normPlace(union)
        val report = networkLoader.loadUnionAggregatedStreaming(
            districtBn = district,
            divisionBn = division,
            upazilaBn = upazila,
            unionBn = union,
            onChunkRecords = { records ->
                val entities = records.map { VoterEntity.fromDomain(it, districtFallback = district) }
                entities.chunked(800).forEach { chunk -> voterDao.insertVoters(chunk) }
            },
            getCurrentDistrictCount = { voterDao.getDistrictVoterCount(district) },
            getCurrentUnionCount = {
                if (unionClean.isNotEmpty()) voterDao.countMatchingUnionRecords(district, unionClean) else 0
            },
            onProgress = onProgress,
        )
        if (report.usedUnionShard && report.unionRecordCount > 0) {
            settingsDao.put(AppSettingEntity(unionSettingsKey(district, upazila, union), "shard"))
        } else if (!report.usedUnionShard && report.districtRecordCount > 0) {
            settingsDao.put(AppSettingEntity("synced_district|${BanglaUtils.normPlace(district)}", report.districtRecordCount.toString()))
            settingsDao.put(AppSettingEntity(unionSettingsKey(district, upazila, union), "district"))
            manifestDao.upsertManifest(DistrictManifestEntity.fromDomain(report.manifestSummary))
        }
        errorLogDao.clearDistrictErrors(district)
        if (report.errors.isNotEmpty()) {
            errorLogDao.insertErrors(report.errors.map { LoadErrorLogEntity.fromDomain(it) })
        }
        report
    }

    /**
     * Memory-safe SQLite-backed search: filters natively in SQLite first and only runs
     * scoring/fuzzy Levenshtein matching on a bounded candidate slice.
     */
    suspend fun searchVoters(filter: SearchFilter): Pair<List<SearchResultItem>, Long> =
        withContext(Dispatchers.IO) {
            val tStart = System.nanoTime()
            val cleanWard = BanglaUtils.toEnNum(filter.ward.trim()).replace(Regex("^0+"), "")
            val cleanDob = BanglaUtils.toEnNum(filter.dob.trim())
            val cleanVoter = BanglaUtils.toEnNum(filter.voterNo.trim())
            val nameTrim = filter.name.trim()
            val fatherTrim = filter.father.trim()
            val motherTrim = filter.mother.trim()

            // First pass: direct SQLite filter including name/father/mother tokens
            var entities = voterDao.queryCandidates(
                district = filter.district.trim(),
                upazila = filter.upazila.trim(),
                unionName = filter.union.trim(),
                gender = filter.gender.trim(),
                ward = cleanWard,
                voterNo = cleanVoter,
                dob = cleanDob,
                area = filter.area.trim(),
                nameQ = nameTrim.split(" ").firstOrNull().orEmpty(),
                fatherQ = fatherTrim.split(" ").firstOrNull().orEmpty(),
                motherQ = motherTrim.split(" ").firstOrNull().orEmpty(),
                limit = 3000,
            )

            // Second pass: if name might be misspelled, try matching by father/mother/2-char prefix first
            if (entities.size < 25 && (fatherTrim.isNotEmpty() || motherTrim.isNotEmpty())) {
                val relaxed = voterDao.queryCandidates(
                    district = filter.district.trim(),
                    upazila = filter.upazila.trim(),
                    unionName = filter.union.trim(),
                    gender = filter.gender.trim(),
                    ward = cleanWard,
                    voterNo = cleanVoter,
                    dob = cleanDob,
                    area = filter.area.trim(),
                    nameQ = "",
                    fatherQ = fatherTrim.split(" ").firstOrNull().orEmpty(),
                    motherQ = motherTrim.split(" ").firstOrNull().orEmpty(),
                    limit = 5000,
                )
                if (relaxed.isNotEmpty()) entities = relaxed
            }

            // Third pass: broad phonetic/fuzzy Levenshtein candidate scan when SQL LIKE finds few matches
            if (entities.size < 20 && (nameTrim.isNotEmpty() || fatherTrim.isNotEmpty() || motherTrim.isNotEmpty())) {
                val nameHint = nameTrim.split(" ").firstOrNull().orEmpty().take(2)
                val byPrefix = if (nameHint.length >= 2) {
                    voterDao.queryCandidates(
                        district = filter.district.trim(),
                        upazila = filter.upazila.trim(),
                        unionName = filter.union.trim(),
                        gender = filter.gender.trim(),
                        ward = cleanWard,
                        voterNo = cleanVoter,
                        dob = cleanDob,
                        area = filter.area.trim(),
                        nameQ = nameHint,
                        fatherQ = "",
                        motherQ = "",
                        limit = 5000,
                    )
                } else emptyList()

                entities = if (byPrefix.size >= 15) {
                    byPrefix
                } else {
                    voterDao.queryFallbackCandidates(
                        district = filter.district.trim(),
                        upazila = filter.upazila.trim(),
                        unionName = filter.union.trim(),
                        gender = filter.gender.trim(),
                        ward = cleanWard,
                        voterNo = cleanVoter,
                        dob = cleanDob,
                        area = filter.area.trim(),
                        limit = 8000,
                    )
                }
            }

            val candidates = entities.map { it.toDomain() }
            val (results, _) = VoterSearchEngine.search(candidates, filter)
            val elapsedMs = maxOf(1L, (System.nanoTime() - tStart) / 1_000_000L)
            results to elapsedMs
        }

    suspend fun findFamilyMembers(target: VoterRecord): List<VoterRecord> =
        withContext(Dispatchers.IO) {
            val entities = voterDao.findFamilyCandidates(
                district = target.district.trim(),
                addr = target.address.trim(),
                father = target.father.trim(),
                mother = target.mother.trim(),
                name = target.name.trim(),
                excludeKey = target.uniqueKey,
                limit = 60,
            )
            VoterSearchEngine.findFamilyMembers(target, entities.map { it.toDomain() })
        }

    suspend fun retryFailedForDistrict(district: String): Int = withContext(Dispatchers.IO) {
        val division = BangladeshData.DISTRICT_TO_DIVISION[district] ?: ""
        val failed = errorLogDao.getErrorsForDistrict(district)
            .map { it.toDomain() }
            .filter { it.url.startsWith("http") && it.errorType != "MISSING" }
        if (failed.isEmpty()) return@withContext 0

        val (recoveredCount, remaining) = networkLoader.retryFailedUrlsStreaming(
            districtBn = district,
            divisionBn = division,
            failedEntries = failed,
            onChunkRecords = { records ->
                val entities = records.map { VoterEntity.fromDomain(it, districtFallback = district) }
                entities.chunked(400).forEach { chunk -> voterDao.insertVoters(chunk) }
            },
        )
        errorLogDao.clearDistrictErrors(district)
        if (remaining.isNotEmpty()) {
            errorLogDao.insertErrors(remaining.map { LoadErrorLogEntity.fromDomain(it) })
        }
        val oldManifest = manifestDao.getManifest(district)?.toDomain()
        if (oldManifest != null) {
            val totalNow = voterDao.getDistrictVoterCount(district)
            val newStatus = if (remaining.isEmpty()) VerificationStatus.VERIFIED else VerificationStatus.PARTIAL
            manifestDao.upsertManifest(
                DistrictManifestEntity.fromDomain(
                    oldManifest.copy(
                        failedFiles = remaining.size,
                        uniqueRecords = totalNow,
                        status = newStatus,
                        lastSyncedAt = System.currentTimeMillis(),
                    ),
                ),
            )
        }
        recoveredCount
    }

    suspend fun clearAllErrors() = withContext(Dispatchers.IO) {
        errorLogDao.clearAllErrors()
    }

    suspend fun toggleSavedVoter(voter: VoterRecord, currentlySaved: Boolean) = withContext(Dispatchers.IO) {
        if (currentlySaved) savedVoterDao.deleteByKey(voter.uniqueKey)
        else savedVoterDao.save(SavedVoterEntity.fromDomain(voter))
    }

    suspend fun removeSavedVoter(key: String) = withContext(Dispatchers.IO) {
        savedVoterDao.deleteByKey(key)
    }

    suspend fun addCandidate(name: String, symbol: String) = withContext(Dispatchers.IO) {
        candidateDao.insert(CandidateEntity(name = name.trim(), symbol = symbol.trim().ifEmpty { "-" }))
    }

    suspend fun deleteCandidate(id: Long) = withContext(Dispatchers.IO) {
        candidateDao.deleteById(id)
    }

    suspend fun saveHistory(entry: SearchHistoryEntry) = withContext(Dispatchers.IO) {
        historyDao.deleteDuplicate(entry.district, entry.name, entry.father, entry.voterNo)
        historyDao.insert(
            SearchHistoryEntity(
                division = entry.division,
                district = entry.district,
                upazila = entry.upazila,
                union = entry.union,
                name = entry.name,
                father = entry.father,
                mother = entry.mother,
                voterNo = entry.voterNo,
                timeLabel = entry.timeLabel,
                timestamp = entry.timestamp,
            ),
        )
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        historyDao.clearAll()
    }

    suspend fun loadUserProfile(): UserProfile = withContext(Dispatchers.IO) {
        val name = settingsDao.get("profile_name") ?: "SHADOW Voter User"
        val sub = settingsDao.get("profile_sub") ?: "সবার জন্য উন্মুক্ত • ২০২৭ প্রো"
        UserProfile(name = name, subtitle = sub)
    }

    suspend fun saveUserProfile(profile: UserProfile) = withContext(Dispatchers.IO) {
        settingsDao.put(AppSettingEntity("profile_name", profile.name.trim().ifEmpty { "SHADOW Voter User" }))
        settingsDao.put(AppSettingEntity("profile_sub", profile.subtitle.trim().ifEmpty { "২০২৭ প্রো" }))
    }

    suspend fun isNoticesRead(): Boolean = withContext(Dispatchers.IO) {
        settingsDao.get("notices_read_v3") == "true"
    }

    suspend fun markNoticesRead() = withContext(Dispatchers.IO) {
        settingsDao.put(AppSettingEntity("notices_read_v3", "true"))
    }

    suspend fun loadDarkMode(): Boolean = withContext(Dispatchers.IO) {
        settingsDao.get("ui_dark_mode") == "true"
    }

    suspend fun saveDarkMode(enabled: Boolean) = withContext(Dispatchers.IO) {
        settingsDao.put(AppSettingEntity("ui_dark_mode", enabled.toString()))
    }

    suspend fun loadConfig(): LoaderConfig = withContext(Dispatchers.IO) {
        val conc = settingsDao.get("cfg_concurrency_v2")?.toIntOrNull()?.coerceIn(2, 10) ?: 8
        val timeout = settingsDao.get("cfg_timeout_v2")?.toIntOrNull()?.coerceIn(8, 45) ?: 18
        val retries = settingsDao.get("cfg_retries_v2")?.toIntOrNull()?.coerceIn(1, 5) ?: 2
        LoaderConfig(
            totalDatabases = BangladeshData.TOTAL_DATABASES,
            maxConcurrency = conc,
            readTimeoutSeconds = timeout,
            connectTimeoutSeconds = 8,
            maxRetries = retries,
            adaptiveConsecutive404Stop = 6,
        )
    }

    suspend fun saveConfig(config: LoaderConfig) = withContext(Dispatchers.IO) {
        val safe = config.copy(maxConcurrency = config.maxConcurrency.coerceIn(2, 10))
        networkLoader.updateConfig(safe)
        settingsDao.put(AppSettingEntity("cfg_concurrency_v2", safe.maxConcurrency.toString()))
        settingsDao.put(AppSettingEntity("cfg_timeout_v2", safe.readTimeoutSeconds.toString()))
        settingsDao.put(AppSettingEntity("cfg_retries_v2", safe.maxRetries.toString()))
    }

    data class DistrictCacheSummary(
        val recordCount: Int,
        val upazilaUnions: Map<String, Set<String>>,
        val manifest: DistrictManifestSummary?,
    )

    data class UnionCacheSummary(
        val isCached: Boolean,
        val unionRecordCount: Int,
        val districtRecordCount: Int,
        val usedUnionShard: Boolean,
        val manifest: DistrictManifestSummary?,
    )

    data class MergedCacheSummary(
        val totalRecords: Int,
        val upazilaUnions: Map<String, Set<String>>,
        val cachedDistricts: List<String>,
    )
}
