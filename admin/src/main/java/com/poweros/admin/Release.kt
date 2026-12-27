package com.poweros.admin

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName

@Keep
data class Release(
    @SerializedName("channel")
    val channel: String = "",

    @SerializedName("version")
    val version: String = "",

    @SerializedName("versionCode")
    val versionCode: Int = 0,

    @SerializedName("releaseDate")
    val releaseDate: String = "",

    @SerializedName("size")
    val size: String = "",

    @SerializedName("downloadUrl")
    val downloadUrl: String = "",

    @SerializedName("sha256")
    val sha256: String = "",

    @SerializedName("changelog")
    val changelog: String = "",

    @SerializedName("freeze")
    val freeze: Boolean = false,

    @SerializedName("releaseArea")
    val releaseArea: String = "PRIMARY",

    @SerializedName("regionTag")
    val regionTag: String = "",

    @SerializedName("branchTag")
    val branchTag: String = "",

    @SerializedName("owner")
    val owner: String = "",

    @SerializedName("approver")
    val approver: String = "",

    @SerializedName("rolloutNotes")
    val rolloutNotes: String = "",

    @SerializedName("isArchived")
    val isArchived: Boolean = false
) {
    val normalizedArea: ReleaseArea get() = ReleaseArea.fromKey(releaseArea)
}

@Keep
enum class ReleaseArea(val key: String, val title: String, val shortLabel: String, val description: String) {
    PRIMARY("PRIMARY", "Primary / Core Builds", "Core", "Base OS & major OTA packages"),
    REGIONAL("REGIONAL", "Regional / Variant Builds", "Regional", "Region, sub-region, variant & custom branch mappings"),
    HOTFIX("HOTFIX", "Hotfixes & Rollback Archive", "Hotfix", "Urgent patches, security fixes & archived rollbacks");

    companion object {
        fun fromKey(key: String?): ReleaseArea = when (key?.trim()?.uppercase()) {
            "REGIONAL", "VARIANT", "COUNTRY" -> REGIONAL
            "HOTFIX", "PATCH", "ROLLBACK", "ARCHIVE" -> HOTFIX
            else -> PRIMARY
        }
    }
}

@Keep
enum class TeamRole(val label: String) {
    RELEASE_LEAD("Release Lead"),
    QA_ENGINEER("QA Engineer"),
    FLEET_OPS("Fleet Ops")
}

@Keep
enum class QueryStatus(val label: String) {
    OPEN("Open"),
    INVESTIGATING("Investigating"),
    SCHEDULED("Scheduled"),
    RESOLVED("Resolved")
}

@Keep
data class SupportQueryItem(
    val id: String,
    val title: String,
    val category: String,
    val channel: String,
    val severity: String,
    val deviceBuild: String,
    val details: String,
    val status: String = QueryStatus.OPEN.label,
    val createdDate: String,
    val responseNote: String = "",
    val assignee: String = "Release Lead"
)

@Keep
data class Announcement(
    @SerializedName("title")
    val title: String = "",

    @SerializedName("date")
    val date: String = "",

    @SerializedName("message")
    val message: String = ""
)

@Keep
data class UpdaterManifest(
    @SerializedName("releases")
    val releases: List<Release> = emptyList(),

    @SerializedName("announcement")
    val announcement: Announcement? = null
)
