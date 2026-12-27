package com.example.core.architecture

import android.content.Context
import com.example.core.engine.OtaEngine
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Fetches, validates, caches, and falls back gracefully across the modular 18huhPOS v3.0 layout.
 * Deduplicates concurrent checks with a Mutex and never throws uncaught exceptions.
 */
object ModularRepoClient {
    private const val PREFS_NAME = "poweros_modular_repo_cache_v3"
    private const val KEY_SNAPSHOT_JSON = "key_snapshot_json"
    private const val KEY_SYNCED_AT = "key_synced_at_ms"

    private val gson = Gson()
    private val fetchMutex = Mutex()
    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .cache(null)
            .build()
    }

    suspend fun loadSnapshot(
        context: Context,
        repo: String = OtaEngine.DEFAULT_REPO_FULL,
        branch: String = OtaEngine.DEFAULT_GITHUB_BRANCH,
        forceNetwork: Boolean = true
    ): ModularRepoSnapshot = withContext(Dispatchers.IO) {
        fetchMutex.withLock {
            val cleanRepo = if (repo.isBlank() || OtaEngine.isLegacyRepo(repo)) OtaEngine.DEFAULT_REPO_FULL else repo.trim()
            val cleanBranch = branch.trim().ifBlank { OtaEngine.DEFAULT_GITHUB_BRANCH }
            val rawBase = "https://raw.githubusercontent.com/$cleanRepo/$cleanBranch/"

            if (forceNetwork) {
                val remote = runCatching { fetchRemoteSnapshot(rawBase) }.getOrNull()
                if (remote != null && remote.registry.repository.isNotBlank()) {
                    val validated = remote.copy(
                        sourceLabel = "18huhPOS Live",
                        isOfflineOrCached = false,
                        syncedAtMs = System.currentTimeMillis()
                    )
                    saveCache(context, validated)
                    return@withLock validated
                }
            }

            // Fallback 1: last valid cached snapshot (supports policy-only or empty catalogs)
            val cached = loadCache(context)
            if (cached != null && cached.syncedAtMs > 0L) {
                return@withLock cached.copy(
                    sourceLabel = "Offline / Cached",
                    isOfflineOrCached = true,
                    errorSummary = if (forceNetwork) "Could not reach $cleanRepo — showing last verified snapshot." else null
                )
            }

            // Fallback 2: bundled seed assets (zero-error offline first run)
            val seeded = loadBundledSeed(context)
            seeded.copy(
                sourceLabel = "Offline / Cached",
                isOfflineOrCached = true,
                errorSummary = if (forceNetwork) "No connection yet — using bundled verified catalog." else null
            )
        }
    }

    private fun isSafeRelativePath(path: String): Boolean {
        val clean = path.trim()
        return clean.isNotBlank() &&
            !clean.startsWith("/") &&
            !clean.contains("..") &&
            !clean.contains("://")
    }

    private fun fetchRemoteSnapshot(rawBase: String): ModularRepoSnapshot? {
        val regText = fetchText("${rawBase}registry/index.json") ?: return null
        val devIdxText = fetchText("${rawBase}devices/index.json") ?: return null
        val registry = gson.fromJson(regText, RepoRegistry::class.java) ?: return null
        val devIdx = gson.fromJson(devIdxText, DevicesIndex::class.java) ?: return null

        val devices = devIdx.devices.filter { isSafeRelativePath(it.path) }.mapNotNull { entry ->
            runCatching {
                fetchText("$rawBase${entry.path.trim()}")?.let { gson.fromJson(it, DeviceProfile::class.java) }
            }.getOrNull()
        }

        val releasePaths = devices.flatMap { it.allActiveReleasePaths() }.filter { isSafeRelativePath(it) }.distinct()
        val releases = releasePaths.mapNotNull { path ->
            runCatching {
                fetchText("$rawBase${path.trim()}")?.let { gson.fromJson(it, ModularReleasePayload::class.java) }
            }.getOrNull()
        }

        val policyText = fetchText("${rawBase}policies/rollout-rules.json")
        val policy = policyText?.let {
            runCatching { gson.fromJson(it, RolloutPolicyRules::class.java) }.getOrNull()
        } ?: RolloutPolicyRules()

        val qIdxText = fetchText("${rawBase}queries/index.json")
        val qIdx = qIdxText?.let {
            runCatching { gson.fromJson(it, QueriesIndex::class.java) }.getOrNull()
        } ?: QueriesIndex()

        val queries = qIdx.queries.filter { isSafeRelativePath(it.path) }.mapNotNull { entry ->
            runCatching {
                fetchText("$rawBase${entry.path.trim()}")?.let { gson.fromJson(it, QueryItemV2::class.java) }
            }.getOrNull()
        }

        return ModularRepoSnapshot(
            registry = registry,
            devicesIndex = devIdx,
            devices = devices,
            releases = releases,
            queriesIndex = qIdx,
            queries = queries,
            policies = policy
        )
    }

    private fun fetchText(url: String): String? {
        if (!EnterprisePortalEngines.isAllowedHttpsUrl(url)) return null
        for (attempt in 1..2) {
            val result = runCatching {
                val sep = if (url.contains("?")) "&" else "?"
                val req = Request.Builder()
                    .url("$url${sep}t=${System.currentTimeMillis()}")
                    .cacheControl(CacheControl.FORCE_NETWORK)
                    .header("Accept", "application/json, text/plain")
                    .header("User-Agent", OtaEngine.USER_AGENT)
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        if (resp.code in 500..599) return@runCatching null to true
                        return@runCatching null to false
                    }
                    val body = resp.body?.string()?.trim().orEmpty()
                    if (body.isBlank() || body.toByteArray(Charsets.UTF_8).size > 512 * 1024) {
                        return@runCatching null to false
                    }
                    if (EnterprisePortalEngines.parseSafeJson(body).isFailure) {
                        return@runCatching null to false
                    }
                    body to false
                }
            }.getOrElse { null to true }
            if (result.first != null) return result.first
            if (!result.second) return null
            if (attempt < 2) {
                try { Thread.sleep(200L) } catch (_: InterruptedException) { return null }
            }
        }
        return null
    }

    fun loadBundledSeed(context: Context): ModularRepoSnapshot = runCatching {
        val am = context.assets
        fun read(path: String): String = am.open("repo_seed/$path").bufferedReader().use { it.readText() }

        val registry = gson.fromJson(read("registry/index.json"), RepoRegistry::class.java) ?: RepoRegistry()
        val devIdx = gson.fromJson(read("devices/index.json"), DevicesIndex::class.java) ?: DevicesIndex()
        val devices = devIdx.devices.filter { isSafeRelativePath(it.path) }.mapNotNull { entry ->
            runCatching { gson.fromJson(read(entry.path.trim()), DeviceProfile::class.java) }.getOrNull()
        }
        val releases = devices.flatMap { it.allActiveReleasePaths() }.filter { isSafeRelativePath(it) }.distinct().mapNotNull { path ->
            runCatching { gson.fromJson(read(path.trim()), ModularReleasePayload::class.java) }.getOrNull()
        }
        val policy = runCatching { gson.fromJson(read("policies/rollout-rules.json"), RolloutPolicyRules::class.java) }.getOrNull()
            ?: RolloutPolicyRules()
        val qIdx = runCatching { gson.fromJson(read("queries/index.json"), QueriesIndex::class.java) }.getOrNull()
            ?: QueriesIndex()
        val queries = qIdx.queries.filter { isSafeRelativePath(it.path) }.mapNotNull { entry ->
            runCatching { gson.fromJson(read(entry.path.trim()), QueryItemV2::class.java) }.getOrNull()
        }

        ModularRepoSnapshot(
            registry = registry,
            devicesIndex = devIdx,
            devices = devices,
            releases = releases,
            queriesIndex = qIdx,
            queries = queries,
            policies = policy,
            sourceLabel = "Offline / Cached",
            isOfflineOrCached = true,
            syncedAtMs = System.currentTimeMillis()
        )
    }.getOrElse {
        ModularRepoSnapshot(
            sourceLabel = "Offline / Fallback",
            isOfflineOrCached = true,
            errorSummary = "Unable to load local catalog snapshot."
        )
    }

    private fun saveCache(context: Context, snapshot: ModularRepoSnapshot) {
        runCatching {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putString(KEY_SNAPSHOT_JSON, gson.toJson(snapshot))
                .putLong(KEY_SYNCED_AT, snapshot.syncedAtMs)
                .apply()
        }
    }

    private fun loadCache(context: Context): ModularRepoSnapshot? = runCatching {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SNAPSHOT_JSON, "").orEmpty()
        if (raw.isBlank()) return@runCatching null
        gson.fromJson(raw, ModularRepoSnapshot::class.java)
    }.getOrNull()
}
