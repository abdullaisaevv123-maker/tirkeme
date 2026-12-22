package com.example.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class GithubRepoRef(
    val owner: String,
    val repo: String
) {
    val repoUrl: String get() = "https://github.com/$owner/$repo"
    val latestReleasePageUrl: String get() = "https://github.com/$owner/$repo/releases/latest"
    val latestTagApiUrl: String get() = "https://api.github.com/repos/$owner/$repo/releases/tags/latest"
    val latestReleaseApiUrl: String get() = "https://api.github.com/repos/$owner/$repo/releases/latest"
}

data class ReleaseInfo(
    val title: String,
    val tagName: String,
    val buildNumber: Int,
    val commitSha: String,
    val publishedAt: String,
    val notes: String,
    val htmlUrl: String
) {
    val uniqueKey: String
        get() = when {
            buildNumber > 0 -> "b_$buildNumber"
            commitSha.isNotBlank() -> "c_$commitSha"
            publishedAt.isNotBlank() -> "p_$publishedAt"
            else -> "t_$tagName"
        }
}

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult
    data class UpToDate(val release: ReleaseInfo?) : UpdateCheckResult
    data object MissingRepo : UpdateCheckResult
    data class Error(val code: Int? = null) : UpdateCheckResult
}

object UpdateChecker {
    private val SAFE_SEGMENT_REGEX = Regex("^[A-Za-z0-9_.\\-]+$")
    private val BUILD_NUMBER_REGEX = Regex("build\\s*#(\\d+)", RegexOption.IGNORE_CASE)
    private val COMMIT_SHA_REGEX = Regex("commit\\s+([a-f0-9]{7,40})", RegexOption.IGNORE_CASE)
    private const val TIMEOUT_MS = 8_000

    fun buildRepoUrlFromSlug(slug: String): String? {
        val parts = slug.trim().split("/")
        if (parts.size != 2) return null
        val owner = parts[0].trim()
        val repo = parts[1].trim().removeSuffix(".git")
        if (!SAFE_SEGMENT_REGEX.matches(owner) || !SAFE_SEGMENT_REGEX.matches(repo)) return null
        return "https://github.com/$owner/$repo"
    }

    fun parseGithubRepo(raw: String): GithubRepoRef? {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
        if (uri.scheme?.lowercase() != "https") return null
        val host = uri.host?.lowercase() ?: return null
        if (host != "github.com" && host != "www.github.com") return null
        val segments = uri.pathSegments
        if (segments.size < 2) return null
        val owner = segments[0].trim()
        val repo = segments[1].trim().removeSuffix(".git")
        if (!SAFE_SEGMENT_REGEX.matches(owner) || !SAFE_SEGMENT_REGEX.matches(repo)) return null
        return GithubRepoRef(owner = owner, repo = repo)
    }

    fun normalizeGithubReleasesUrl(raw: String): String? =
        parseGithubRepo(raw)?.latestReleasePageUrl

    suspend fun checkForUpdate(
        repoUrl: String,
        currentBuildNumber: Int,
        currentCommitSha: String
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val ref = parseGithubRepo(repoUrl) ?: return@withContext UpdateCheckResult.MissingRepo

        val response = fetchJson(ref.latestTagApiUrl)
            ?: fetchJson(ref.latestReleaseApiUrl)
            ?: return@withContext UpdateCheckResult.Error()

        val (statusCode, bodyText) = response
        if (statusCode != HttpURLConnection.HTTP_OK || bodyText.isNullOrBlank()) {
            return@withContext UpdateCheckResult.Error(code = statusCode)
        }

        val release = runCatching { parseReleaseJson(bodyText, ref) }.getOrNull()
            ?: return@withContext UpdateCheckResult.Error()

        val isNewer = isRemoteNewer(
            remote = release,
            localBuildNumber = currentBuildNumber,
            localCommitSha = currentCommitSha.trim().lowercase()
        )
        if (isNewer) {
            UpdateCheckResult.UpdateAvailable(release)
        } else {
            UpdateCheckResult.UpToDate(release)
        }
    }

    private fun isRemoteNewer(
        remote: ReleaseInfo,
        localBuildNumber: Int,
        localCommitSha: String
    ): Boolean {
        if (remote.buildNumber > 0 && localBuildNumber > 0) {
            return remote.buildNumber > localBuildNumber
        }
        if (remote.buildNumber > 0 && localBuildNumber <= 0) {
            // Current build wasn't stamped by GitHub Actions (e.g., local preview); don't spam startup
            return false
        }
        if (remote.commitSha.isNotBlank() && localCommitSha.isNotBlank()) {
            return !remote.commitSha.startsWith(localCommitSha) &&
                !localCommitSha.startsWith(remote.commitSha)
        }
        return false
    }

    private fun parseReleaseJson(jsonText: String, ref: GithubRepoRef): ReleaseInfo {
        val obj = JSONObject(jsonText)
        val tagName = obj.optString("tag_name").ifBlank { "latest" }
        val title = obj.optString("name").ifBlank { tagName }
        val body = obj.optString("body")
        val publishedAt = obj.optString("published_at")
        val rawHtmlUrl = obj.optString("html_url")
        val safeHtmlUrl = if (rawHtmlUrl.startsWith("https://github.com/")) {
            rawHtmlUrl
        } else {
            ref.latestReleasePageUrl
        }
        val parsedBuild = BUILD_NUMBER_REGEX.find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: BUILD_NUMBER_REGEX.find(title)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: 0
        val parsedCommit = COMMIT_SHA_REGEX.find(body)?.groupValues?.getOrNull(1)?.lowercase().orEmpty()

        return ReleaseInfo(
            title = title,
            tagName = tagName,
            buildNumber = parsedBuild,
            commitSha = parsedCommit,
            publishedAt = publishedAt,
            notes = body.trim().take(400),
            htmlUrl = safeHtmlUrl
        )
    }

    private fun fetchJson(urlString: String): Pair<Int, String?>? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "Mashyguu-Android-App")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else null
            val text = stream?.bufferedReader()?.use { it.readText() }
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                null
            } else {
                code to text
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
