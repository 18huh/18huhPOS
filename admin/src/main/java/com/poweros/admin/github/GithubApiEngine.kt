package com.poweros.admin.github

import com.poweros.admin.ReleasePublisher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.encodeUtf8
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Native GitHub REST API Pipeline for Power OS Admin Console.
 * Directly publishes releases, tags, and announcements to the configured repository (default: 18huhPOS).
 */
object GithubApiEngine {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .cache(null)
            .build()
    }

    private const val GITHUB_API_BASE = "${ReleasePublisher.GITHUB_API_BASE}/repos"
    private const val USER_AGENT = "PowerOS-Admin"

    private fun authHeader(token: String): String {
        val clean = token.trim()
        return if (clean.startsWith("github_pat_")) "Bearer $clean" else "token $clean"
    }

    data class ManifestContent(
        val sha: String,
        val jsonObject: JSONObject,
        val rawJson: String
    )

    sealed interface PushResult {
        data class Success(
            val statusCode: Int,
            val commitSha: String,
            val message: String
        ) : PushResult

        data class Failure(
            val statusCode: Int,
            val errorMessage: String,
            val isAuthIssue: Boolean
        ) : PushResult
    }

    suspend fun getRemoteManifest(
        repo: String = ReleasePublisher.DEFAULT_REPO,
        token: String? = null,
        branch: String = ReleasePublisher.DEFAULT_BRANCH,
        manifestPath: String = ReleasePublisher.UPDATER_JSON_PATH
    ): ManifestContent? = withContext(Dispatchers.IO) {
        val cleanRepo = repo.trim().ifBlank { ReleasePublisher.DEFAULT_REPO }
        val cleanBranch = branch.trim().ifBlank { ReleasePublisher.DEFAULT_BRANCH }
        val cleanPath = manifestPath.trim().ifBlank { ReleasePublisher.UPDATER_JSON_PATH }

        try {
            val url = "$GITHUB_API_BASE/$cleanRepo/contents/$cleanPath?ref=$cleanBranch&t=${System.currentTimeMillis()}"
            val reqBuilder = Request.Builder()
                .url(url)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("Accept", "application/vnd.github.v3+json")
                .header("User-Agent", USER_AGENT)

            if (!token.isNullOrBlank()) {
                reqBuilder.header("Authorization", authHeader(token))
            }

            httpClient.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val bodyStr = response.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                val sha = json.optString("sha", "")
                val base64Content = json.optString("content", "").replace("\n", "").replace("\r", "")
                val decodedString = if (base64Content.isNotEmpty()) {
                    base64Content.decodeBase64()?.utf8() ?: "{}"
                } else {
                    "{}"
                }
                ManifestContent(
                    sha = sha,
                    jsonObject = JSONObject(decodedString),
                    rawJson = decodedString
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun pushManifestUpdate(
        repo: String = ReleasePublisher.DEFAULT_REPO,
        token: String?,
        commitMessage: String,
        branch: String = ReleasePublisher.DEFAULT_BRANCH,
        manifestPath: String = ReleasePublisher.UPDATER_JSON_PATH,
        transform: (JSONObject) -> Unit
    ): PushResult = withContext(Dispatchers.IO) {
        val cleanToken = token?.trim().orEmpty()
        if (cleanToken.isBlank()) {
            return@withContext PushResult.Failure(
                statusCode = 401,
                errorMessage = "GitHub Personal Access Token (PAT) not configured.",
                isAuthIssue = true
            )
        }
        val cleanRepo = repo.trim().ifBlank { ReleasePublisher.DEFAULT_REPO }
        val cleanBranch = branch.trim().ifBlank { ReleasePublisher.DEFAULT_BRANCH }
        val cleanPath = manifestPath.trim().ifBlank { ReleasePublisher.UPDATER_JSON_PATH }

        try {
            val current = getRemoteManifest(cleanRepo, cleanToken, cleanBranch, cleanPath)
            val currentSha = current?.sha.orEmpty()
            val targetJson = current?.jsonObject ?: JSONObject().apply {
                put("releases", JSONArray())
                put("announcement", JSONObject())
            }

            transform(targetJson)
            val updatedJsonString = targetJson.toString(2).replace("\\/", "/")
            val base64Encoded = updatedJsonString.encodeUtf8().base64()

            val payload = JSONObject().apply {
                put("message", commitMessage)
                put("content", base64Encoded)
                if (currentSha.isNotEmpty()) {
                    put("sha", currentSha)
                }
                put("branch", cleanBranch)
            }

            val requestBody = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url("$GITHUB_API_BASE/$cleanRepo/contents/$cleanPath")
                .header("Accept", "application/vnd.github.v3+json")
                .header("User-Agent", USER_AGENT)
                .header("Authorization", authHeader(cleanToken))
                .put(requestBody)
                .build()

            httpClient.newCall(request).execute().use { response ->
                val code = response.code
                val respBody = response.body?.string().orEmpty()

                if (response.isSuccessful) {
                    val respJson = try { JSONObject(respBody) } catch (_: Exception) { JSONObject() }
                    val commitSha = respJson.optJSONObject("commit")?.optString("sha", "latest") ?: "ok"
                    PushResult.Success(
                        statusCode = code,
                        commitSha = commitSha,
                        message = "Remote $cleanPath successfully committed to $cleanBranch"
                    )
                } else {
                    val detail = try {
                        JSONObject(respBody).optString("message", "HTTP $code")
                    } catch (_: Exception) {
                        "HTTP $code: ${response.message}"
                    }
                    val errorMsg = when (code) {
                        401 -> "Unauthorized (HTTP 401): invalid or expired token"
                        403 -> "Forbidden / rate limit exceeded (HTTP 403): $detail"
                        404 -> "Repository or branch not found (HTTP 404): $detail"
                        409 -> "Commit conflict (HTTP 409): refresh manifest and retry"
                        else -> detail
                    }
                    PushResult.Failure(
                        statusCode = code,
                        errorMessage = errorMsg,
                        isAuthIssue = (code == 401 || code == 403)
                    )
                }
            }
        } catch (e: Exception) {
            PushResult.Failure(
                statusCode = 0,
                errorMessage = e.message ?: "Network error communicating with GitHub API",
                isAuthIssue = false
            )
        }
    }
}
