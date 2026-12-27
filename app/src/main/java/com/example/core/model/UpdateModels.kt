package com.example.core.model

import androidx.annotation.Keep
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName
import java.lang.reflect.Type

@Keep
data class UpdateRelease(
    @SerializedName(value = "version", alternate = ["version_name", "versionName", "release_version", "version_str", "ver"])
    val version: String = "",

    @SerializedName(value = "versionCode", alternate = ["version_code", "version_Code", "v_code", "ver_code", "build_number"])
    val versionCode: Int = 0,

    @SerializedName(value = "releaseDate", alternate = ["release_date", "date", "published_at", "timestamp"])
    val releaseDate: String = "",

    @SerializedName(value = "size", alternate = ["package_size", "file_size", "filesize"])
    val size: String = "",

    @SerializedName(value = "zipUrl", alternate = ["zip_url", "url", "download_url", "downloadUrl", "package_url", "file_url"])
    val zipUrl: String = "",

    @SerializedName(value = "changelog", alternate = ["change_log", "description", "notes", "release_notes"])
    val changelog: String = "",

    @SerializedName(value = "channel", alternate = ["release_channel", "track"])
    val channel: String = "stable",

    @SerializedName(value = "sha256", alternate = ["checksum", "hash", "sha_256"])
    val sha256: String = "",

    @SerializedName(value = "freeze", alternate = ["is_frozen", "frozen"])
    val freeze: Boolean = false,

    @SerializedName(value = "releaseArea", alternate = ["release_area", "area"])
    val releaseArea: String = "PRIMARY",

    @SerializedName(value = "regionTag", alternate = ["region_tag", "region", "csc", "nv_tag"])
    val regionTag: String = "",

    @SerializedName(value = "branchTag", alternate = ["branch_tag", "oem_branch"])
    val branchTag: String = "",

    @SerializedName(value = "owner", alternate = ["release_owner", "maintainer"])
    val owner: String = "",

    @SerializedName(value = "approver", alternate = ["approved_by"])
    val approver: String = "",

    @SerializedName(value = "rolloutNotes", alternate = ["rollout_notes", "approval_notes"])
    val rolloutNotes: String = "",

    @SerializedName(value = "isArchived", alternate = ["is_archived", "archived"])
    val isArchived: Boolean = false
) {
    val downloadUrl: String get() = zipUrl
    val isValid: Boolean get() = versionCode > 0 && (version.isNotBlank() || zipUrl.isNotBlank())
    val normalizedArea: String get() = when (releaseArea.trim().uppercase()) {
        "REGIONAL", "VARIANT", "COUNTRY" -> "REGIONAL"
        "HOTFIX", "PATCH", "ROLLBACK", "ARCHIVE" -> "HOTFIX"
        else -> "PRIMARY"
    }
}

class UpdateReleaseDeserializer : JsonDeserializer<UpdateRelease> {
    override fun deserialize(
        json: JsonElement?,
        typeOfT: Type?,
        context: JsonDeserializationContext?
    ): UpdateRelease {
        if (json == null || !json.isJsonObject) {
            return UpdateRelease()
        }
        val obj = json.asJsonObject

        fun getFirstString(vararg keys: String): String {
            for (k in keys) {
                if (obj.has(k) && !obj.get(k).isJsonNull) {
                    val element = obj.get(k)
                    return if (element.isJsonPrimitive) element.asString.trim() else element.toString()
                }
            }
            return ""
        }

        fun getVersionCode(): Int {
            val keys = arrayOf("versionCode", "version_code", "version_Code", "v_code", "ver_code", "build_number", "code")
            for (k in keys) {
                if (obj.has(k) && !obj.get(k).isJsonNull) {
                    val elem = obj.get(k)
                    try {
                        if (elem.isJsonPrimitive) {
                            val prim = elem.asJsonPrimitive
                            if (prim.isNumber) return prim.asInt
                            val str = prim.asString.trim()
                            val digitsOnly = str.filter { it.isDigit() }
                            if (digitsOnly.isNotEmpty()) {
                                return digitsOnly.toInt()
                            }
                        }
                    } catch (_: Exception) {}
                }
            }
            return 0
        }

        fun getBoolean(vararg keys: String): Boolean {
            for (k in keys) {
                if (obj.has(k) && !obj.get(k).isJsonNull) {
                    val elem = obj.get(k)
                    if (elem.isJsonPrimitive) {
                        val prim = elem.asJsonPrimitive
                        if (prim.isBoolean) return prim.asBoolean
                        val s = prim.asString.trim().lowercase()
                        return s == "true" || s == "1" || s == "yes"
                    }
                }
            }
            return false
        }

        val version = getFirstString("version", "version_name", "versionName", "release_version", "version_str", "ver")
        val versionCode = getVersionCode()
        val releaseDate = getFirstString("releaseDate", "release_date", "date", "published_at", "timestamp")
        val size = getFirstString("size", "package_size", "file_size", "filesize")
        val zipUrl = getFirstString("zipUrl", "zip_url", "url", "download_url", "downloadUrl", "package_url", "file_url")
        val changelog = getFirstString("changelog", "change_log", "description", "notes", "release_notes")
        val channel = getFirstString("channel", "release_channel", "track").ifBlank { "stable" }
        val sha256 = getFirstString("sha256", "checksum", "hash", "sha_256")
        val freeze = getBoolean("freeze", "is_frozen", "frozen")
        val releaseArea = getFirstString("releaseArea", "release_area", "area").ifBlank { "PRIMARY" }
        val regionTag = getFirstString("regionTag", "region_tag", "region", "csc", "nv_tag")
        val branchTag = getFirstString("branchTag", "branch_tag", "oem_branch")
        val owner = getFirstString("owner", "release_owner", "maintainer")
        val approver = getFirstString("approver", "approved_by")
        val rolloutNotes = getFirstString("rolloutNotes", "rollout_notes", "approval_notes")
        val isArchived = getBoolean("isArchived", "is_archived", "archived")

        return UpdateRelease(
            version = version,
            versionCode = versionCode,
            releaseDate = releaseDate,
            size = size,
            zipUrl = zipUrl,
            changelog = changelog,
            channel = channel,
            sha256 = sha256,
            freeze = freeze,
            releaseArea = releaseArea,
            regionTag = regionTag,
            branchTag = branchTag,
            owner = owner,
            approver = approver,
            rolloutNotes = rolloutNotes,
            isArchived = isArchived
        )
    }
}

@Keep
data class SystemAnnouncement(
    @SerializedName(value = "title", alternate = ["announcement_title", "header"])
    val title: String = "",

    @SerializedName(value = "date", alternate = ["release_date", "published_at", "timestamp"])
    val date: String = "",

    @SerializedName(value = "message", alternate = ["body", "content", "announcement_message", "text"])
    val message: String = ""
)

@Keep
data class ManifestResponse(
    @SerializedName(value = "announcement", alternate = ["notice", "alert"])
    val announcement: SystemAnnouncement? = null,

    @SerializedName(value = "channels", alternate = ["tracks"])
    val channels: Map<String, UpdateRelease>? = null,

    @SerializedName(value = "releases", alternate = ["all_releases", "release_list"])
    val releases: List<UpdateRelease>? = null,

    @SerializedName("stable")
    val stable: UpdateRelease? = null,

    @SerializedName("beta")
    val beta: UpdateRelease? = null,

    @SerializedName(value = "version", alternate = ["version_name", "versionName", "release_version", "version_str", "ver"])
    val version: String? = null,

    @SerializedName(value = "versionCode", alternate = ["version_code", "version_Code", "v_code", "ver_code", "build_number"])
    val versionCode: Int? = null,

    @SerializedName(value = "releaseDate", alternate = ["release_date", "date", "published_at", "timestamp"])
    val releaseDate: String? = null,

    @SerializedName(value = "size", alternate = ["package_size", "file_size"])
    val size: String? = null,

    @SerializedName(value = "zipUrl", alternate = ["zip_url", "url", "download_url", "downloadUrl", "package_url", "file_url"])
    val zipUrl: String? = null,

    @SerializedName(value = "changelog", alternate = ["change_log", "description", "notes", "release_notes"])
    val changelog: String? = null,

    @SerializedName(value = "sha256", alternate = ["checksum", "hash", "sha_256"])
    val sha256: String? = null,

    @SerializedName(value = "freeze", alternate = ["is_frozen", "frozen"])
    val freeze: Boolean? = null
)

object OtaGson {
    val instance: Gson by lazy {
        GsonBuilder()
            .registerTypeAdapter(UpdateRelease::class.java, UpdateReleaseDeserializer())
            .create()
    }
}

@Keep
enum class SystemUpdateStatus {
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    DOWNLOADING,
    READY_TO_INSTALL,
    ERROR
}

@Keep
enum class ReleaseChannel(val displayName: String, val tag: String) {
    STABLE("Stable", "stable"),
    BETA("Beta", "beta"),
    CANARY("Canary / Test", "canary")
}

@Keep
enum class SyncState(val label: String) {
    SYNCED("Synced"),
    CHECKING("Checking"),
    OFFLINE("Offline"),
    FALLBACK("Fallback"),
    ERROR("Error")
}

@Keep
data class DeviceFirmwareInfo(
    val model: String,
    val manufacturer: String,
    val buildId: String,
    val androidVersion: String,
    val securityPatch: String,
    val branchTag: String,
    val regionTag: String
) {
    companion object {
        fun fromSystemBuild(buildVersion: String): DeviceFirmwareInfo {
            val model = try { android.os.Build.MODEL.ifBlank { "PowerOS Device" } } catch (_: Throwable) { "PowerOS Device" }
            val mfg = try { android.os.Build.MANUFACTURER.ifBlank { "OEM" } } catch (_: Throwable) { "OEM" }
            val display = try { android.os.Build.DISPLAY.ifBlank { buildVersion } } catch (_: Throwable) { buildVersion }
            val release = try { android.os.Build.VERSION.RELEASE.ifBlank { "14" } } catch (_: Throwable) { "14" }
            val patch = try { android.os.Build.VERSION.SECURITY_PATCH.ifBlank { "Standard" } } catch (_: Throwable) { "Standard" }
            // Zero hardcoded region/branch tags: keep empty until selected from the live registry or entered by user
            return DeviceFirmwareInfo(
                model = model,
                manufacturer = mfg,
                buildId = display,
                androidVersion = release,
                securityPatch = patch,
                branchTag = "",
                regionTag = ""
            )
        }
    }
}

@Keep
data class SupportQuery(
    val id: String,
    val title: String,
    val category: String,
    val details: String,
    val deviceBuild: String,
    val status: String, // Open, Investigating, Scheduled, Resolved
    val createdDate: String,
    val responseNote: String = ""
)
