package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.bangladesh.BanglaUtils
import com.example.data.model.CandidateProfile
import com.example.data.model.DistrictManifestSummary
import com.example.data.model.LoadErrorEntry
import com.example.data.model.SearchHistoryEntry
import com.example.data.model.SourceLoadReport
import com.example.data.model.VerificationStatus
import com.example.data.model.VoterRecord
import org.json.JSONArray
import org.json.JSONObject

@Entity(
    tableName = "voters",
    indices = [
        Index(value = ["district"]),
        Index(value = ["voterNo"]),
        Index(value = ["district", "upazila"]),
        Index(value = ["district", "upazila", "union"]),
        Index(value = ["name"]),
        Index(value = ["father"]),
    ],
)
data class VoterEntity(
    @PrimaryKey val uniqueKey: String,
    val areaCode: String,
    val gender: String,
    val serial: String,
    val name: String,
    val voterNo: String,
    val father: String,
    val mother: String,
    val occupation: String,
    val dob: String,
    val birthYear: String,
    val age: String,
    val address: String,
    val village: String,
    val union: String,
    val upazila: String,
    val district: String,
    val ward: String,
    val nameEn: String,
    val fatherEn: String,
    val motherEn: String,
    val division: String,
    val sourceId: String,
    val sourceFile: String,
) {
    fun toDomain(): VoterRecord = VoterRecord(
        uniqueKey = uniqueKey,
        areaCode = areaCode,
        gender = gender,
        serial = serial,
        name = name,
        voterNo = voterNo,
        father = father,
        mother = mother,
        occupation = occupation,
        dob = dob,
        birthYear = birthYear,
        age = age,
        address = address,
        village = village,
        union = union,
        upazila = upazila,
        district = district,
        ward = ward,
        nameEn = nameEn,
        fatherEn = fatherEn,
        motherEn = motherEn,
        division = division,
        sourceId = sourceId,
        sourceFile = sourceFile,
        nName = BanglaUtils.normBn("$name $nameEn"),
        nFather = BanglaUtils.normBn("$father $fatherEn"),
        nMother = BanglaUtils.normBn("$mother $motherEn"),
        nUp = BanglaUtils.normPlace(upazila),
        nUn = BanglaUtils.normPlace(union),
        nAddr = BanglaUtils.normBn("$village $address"),
        nWard = BanglaUtils.toEnNum(ward).replace(Regex("^0+"), ""),
        nDob = BanglaUtils.toEnNum("$dob $birthYear"),
        nVoter = BanglaUtils.toEnNum(voterNo),
    )

    companion object {
        fun fromDomain(r: VoterRecord, districtFallback: String = ""): VoterEntity = VoterEntity(
            uniqueKey = r.uniqueKey,
            areaCode = r.areaCode,
            gender = r.gender,
            serial = r.serial,
            name = r.name,
            voterNo = r.voterNo,
            father = r.father,
            mother = r.mother,
            occupation = r.occupation,
            dob = r.dob,
            birthYear = r.birthYear,
            age = r.age,
            address = r.address,
            village = r.village,
            union = r.union,
            upazila = r.upazila,
            district = r.district.ifBlank { districtFallback },
            ward = r.ward,
            nameEn = r.nameEn,
            fatherEn = r.fatherEn,
            motherEn = r.motherEn,
            division = r.division,
            sourceId = r.sourceId,
            sourceFile = r.sourceFile,
        )
    }
}

@Entity(tableName = "district_manifests")
data class DistrictManifestEntity(
    @PrimaryKey val district: String,
    val totalSourcesChecked: Int,
    val sourcesFound: Int,
    val sourcesSucceeded: Int,
    val expectedFiles: Int,
    val loadedFiles: Int,
    val failedFiles: Int,
    val notFoundFiles: Int,
    val totalRawRecords: Int,
    val uniqueRecords: Int,
    val totalUpazilas: Int,
    val totalUnions: Int,
    val durationMs: Long,
    val lastSyncedAt: Long,
    val status: String,
    val sourceReportsJson: String,
) {
    fun toDomain(): DistrictManifestSummary {
        val reports = mutableListOf<SourceLoadReport>()
        try {
            val arr = JSONArray(sourceReportsJson)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                reports.add(
                    SourceLoadReport(
                        sourceId = o.optString("sourceId"),
                        repoName = o.optString("repoName"),
                        primaryUrl = o.optString("primaryUrl"),
                        mirrorUsed = o.optBoolean("mirrorUsed"),
                        manifestFound = o.optBoolean("manifestFound"),
                        discoveryMode = o.optString("discoveryMode"),
                        expectedMetaCount = o.optInt("expectedMetaCount"),
                        loadedMetaCount = o.optInt("loadedMetaCount"),
                        expectedSampleCount = o.optInt("expectedSampleCount"),
                        loadedSampleCount = o.optInt("loadedSampleCount"),
                        expectedDataChunks = o.optInt("expectedDataChunks"),
                        loadedDataChunks = o.optInt("loadedDataChunks"),
                        failedCount = o.optInt("failedCount"),
                        notFoundCount = o.optInt("notFoundCount"),
                        retriedCount = o.optInt("retriedCount"),
                        recordsParsed = o.optInt("recordsParsed"),
                        durationMs = o.optLong("durationMs"),
                        status = runCatching { VerificationStatus.valueOf(o.optString("status")) }
                            .getOrDefault(VerificationStatus.PARTIAL),
                    ),
                )
            }
        } catch (_: Exception) {
            // Leave reports empty if corrupted JSON
        }
        return DistrictManifestSummary(
            district = district,
            totalSourcesChecked = totalSourcesChecked,
            sourcesFound = sourcesFound,
            sourcesSucceeded = sourcesSucceeded,
            expectedFiles = expectedFiles,
            loadedFiles = loadedFiles,
            failedFiles = failedFiles,
            notFoundFiles = notFoundFiles,
            totalRawRecords = totalRawRecords,
            uniqueRecords = uniqueRecords,
            totalUpazilas = totalUpazilas,
            totalUnions = totalUnions,
            durationMs = durationMs,
            lastSyncedAt = lastSyncedAt,
            status = runCatching { VerificationStatus.valueOf(status) }
                .getOrDefault(VerificationStatus.CACHE_ONLY),
            sourceReports = reports,
        )
    }

    companion object {
        fun fromDomain(s: DistrictManifestSummary): DistrictManifestEntity {
            val arr = JSONArray()
            s.sourceReports.forEach { r ->
                arr.put(
                    JSONObject().apply {
                        put("sourceId", r.sourceId)
                        put("repoName", r.repoName)
                        put("primaryUrl", r.primaryUrl)
                        put("mirrorUsed", r.mirrorUsed)
                        put("manifestFound", r.manifestFound)
                        put("discoveryMode", r.discoveryMode)
                        put("expectedMetaCount", r.expectedMetaCount)
                        put("loadedMetaCount", r.loadedMetaCount)
                        put("expectedSampleCount", r.expectedSampleCount)
                        put("loadedSampleCount", r.loadedSampleCount)
                        put("expectedDataChunks", r.expectedDataChunks)
                        put("loadedDataChunks", r.loadedDataChunks)
                        put("failedCount", r.failedCount)
                        put("notFoundCount", r.notFoundCount)
                        put("retriedCount", r.retriedCount)
                        put("recordsParsed", r.recordsParsed)
                        put("durationMs", r.durationMs)
                        put("status", r.status.name)
                    },
                )
            }
            return DistrictManifestEntity(
                district = s.district,
                totalSourcesChecked = s.totalSourcesChecked,
                sourcesFound = s.sourcesFound,
                sourcesSucceeded = s.sourcesSucceeded,
                expectedFiles = s.expectedFiles,
                loadedFiles = s.loadedFiles,
                failedFiles = s.failedFiles,
                notFoundFiles = s.notFoundFiles,
                totalRawRecords = s.totalRawRecords,
                uniqueRecords = s.uniqueRecords,
                totalUpazilas = s.totalUpazilas,
                totalUnions = s.totalUnions,
                durationMs = s.durationMs,
                lastSyncedAt = s.lastSyncedAt,
                status = s.status.name,
                sourceReportsJson = arr.toString(),
            )
        }
    }
}

@Entity(tableName = "load_error_logs", indices = [Index(value = ["district"])])
data class LoadErrorLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val district: String,
    val sourceId: String,
    val fileType: String,
    val url: String,
    val httpCode: Int?,
    val errorType: String,
    val message: String,
    val attempts: Int,
    val timestamp: Long,
) {
    fun toDomain() = LoadErrorEntry(
        id = id,
        district = district,
        sourceId = sourceId,
        fileType = fileType,
        url = url,
        httpCode = httpCode,
        errorType = errorType,
        message = message,
        attempts = attempts,
        timestamp = timestamp,
    )

    companion object {
        fun fromDomain(e: LoadErrorEntry) = LoadErrorLogEntity(
            district = e.district,
            sourceId = e.sourceId,
            fileType = e.fileType,
            url = e.url,
            httpCode = e.httpCode,
            errorType = e.errorType,
            message = e.message,
            attempts = e.attempts,
            timestamp = e.timestamp,
        )
    }
}

@Entity(tableName = "saved_voters")
data class SavedVoterEntity(
    @PrimaryKey val uniqueKey: String,
    val voterNo: String,
    val name: String,
    val nameEn: String,
    val father: String,
    val fatherEn: String,
    val mother: String,
    val motherEn: String,
    val gender: String,
    val occupation: String,
    val dob: String,
    val age: String,
    val ward: String,
    val serial: String,
    val areaCode: String,
    val address: String,
    val union: String,
    val upazila: String,
    val district: String,
    val savedAt: Long = System.currentTimeMillis(),
) {
    fun toDomain(): VoterRecord = VoterRecord(
        uniqueKey = uniqueKey,
        areaCode = areaCode,
        gender = gender,
        serial = serial,
        name = name,
        voterNo = voterNo,
        father = father,
        mother = mother,
        occupation = occupation,
        dob = dob,
        age = age,
        address = address,
        union = union,
        upazila = upazila,
        district = district,
        ward = ward,
        nameEn = nameEn,
        fatherEn = fatherEn,
        motherEn = motherEn,
        nName = BanglaUtils.normBn("$name $nameEn"),
        nFather = BanglaUtils.normBn("$father $fatherEn"),
        nMother = BanglaUtils.normBn("$mother $motherEn"),
        nUp = BanglaUtils.normPlace(upazila),
        nUn = BanglaUtils.normPlace(union),
        nAddr = BanglaUtils.normBn(address),
        nWard = BanglaUtils.toEnNum(ward).replace(Regex("^0+"), ""),
        nDob = BanglaUtils.toEnNum(dob),
        nVoter = BanglaUtils.toEnNum(voterNo),
    )

    companion object {
        fun fromDomain(r: VoterRecord) = SavedVoterEntity(
            uniqueKey = r.uniqueKey,
            voterNo = r.voterNo,
            name = r.name,
            nameEn = r.nameEn,
            father = r.father,
            fatherEn = r.fatherEn,
            mother = r.mother,
            motherEn = r.motherEn,
            gender = r.gender,
            occupation = r.occupation,
            dob = r.dob,
            age = r.age,
            ward = r.ward,
            serial = r.serial,
            areaCode = r.areaCode,
            address = r.address,
            union = r.union,
            upazila = r.upazila,
            district = r.district,
        )
    }
}

@Entity(tableName = "candidates")
data class CandidateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val symbol: String,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun toDomain() = CandidateProfile(id = id, name = name, symbol = symbol, createdAt = createdAt)
}

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val division: String,
    val district: String,
    val upazila: String,
    val union: String,
    val name: String,
    val father: String,
    val mother: String,
    val voterNo: String,
    val timeLabel: String,
    val timestamp: Long = System.currentTimeMillis(),
) {
    fun toDomain() = SearchHistoryEntry(
        id = id,
        division = division,
        district = district,
        upazila = upazila,
        union = union,
        name = name,
        father = father,
        mother = mother,
        voterNo = voterNo,
        timeLabel = timeLabel,
        timestamp = timestamp,
    )
}

@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey val key: String,
    val value: String,
)
