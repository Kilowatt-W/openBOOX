
package org.openboox.app.update

import android.content.Context
import android.content.pm.PackageManager
import org.json.JSONArray
import org.openboox.app.BuildConfig
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

internal object GitHubUpdates {
    private const val REPOSITORY = "Kilowatt-W/kw-releases"
    private const val PAGE_SIZE = 50
    private const val MAX_PAGES = 10
    private const val MAX_RESPONSE = 4 * 1024 * 1024
    private const val MAX_APK = 64L * 1024 * 1024
    private val downloadHosts = setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")

    data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {
        override fun compareTo(other: Version): Int =
            compareValuesBy(this, other, Version::major, Version::minor, Version::patch)
    }

    data class Release(val version: Version, val label: String, val url: URI, val size: Long, val digest: String)

    fun check(): Release? {
        val installed = version(BuildConfig.VERSION_NAME) ?: throw IOException("Unrecognized app version")
        var newest: Release? = null
        for (page in 1..MAX_PAGES) {
            val url = URI("https://api.github.com/repos/$REPOSITORY/releases?per_page=$PAGE_SIZE&page=$page")
            val result = fetch(url, setOf("api.github.com"), "application/vnd.github+json") { input ->
                val data = java.io.ByteArrayOutputStream()
                input.copyWithin(MAX_RESPONSE.toLong()) { buffer, count -> data.write(buffer, 0, count) }
                JSONArray(data.toString(Charsets.UTF_8.name()))
            }
            val candidate = newestRelease(result, installed)
            if (candidate != null && (newest == null || candidate.version > newest.version)) newest = candidate
            if (result.length() < PAGE_SIZE) return newest
        }
        // Keep a useful result even if the shared feed has more releases.
        return newest
    }

    fun newestRelease(json: JSONArray, installed: Version): Release? =
        (0 until json.length()).asSequence().mapNotNull { json.optJSONObject(it) }.mapNotNull { entry ->
            if (entry.optBoolean("draft") || entry.optBoolean("prerelease")) return@mapNotNull null
            val tag = entry.optString("tag_name")
            if (!tag.startsWith("openboox-v")) return@mapNotNull null
            val label = tag.removePrefix("openboox-v")
            val version = version(label)?.takeIf { it > installed } ?: return@mapNotNull null
            val assets = entry.optJSONArray("assets") ?: return@mapNotNull null
            val name = "openBOOX-$label.apk"
            val expected = URI("https://github.com/$REPOSITORY/releases/download/$tag/$name")
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                if (asset.optString("name") != name || asset.optString("state") != "uploaded") continue
                val size = asset.optLong("size")
                val digest = asset.optString("digest")
                if (size !in 1..MAX_APK || !digest.matches(DIGEST)) continue
                if (!expected.toString().equals(asset.optString("browser_download_url"), ignoreCase = true)) continue
                return@mapNotNull Release(version, label, expected, size, digest.removePrefix("sha256:"))
            }
            null
        }.maxByOrNull(Release::version)

    fun downloadAndVerify(context: Context, release: Release) {
        val temp = File.createTempFile("update-", ".apk", context.cacheDir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            temp.outputStream().buffered().use { output ->
                val bytes = fetch(release.url, downloadHosts, "application/octet-stream") { input ->
                    input.copyWithin(release.size) { buffer, count ->
                        output.write(buffer, 0, count)
                        digest.update(buffer, 0, count)
                    }
                }
                check(bytes == release.size) { "Unexpected APK length" }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            check(hash.equals(release.digest, ignoreCase = true)) { "APK digest mismatch" }
            verifyPackage(context, temp, release.label)
            Files.move(temp.toPath(), verifiedApk(context).toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            temp.delete()
        }
    }

    @Suppress("DEPRECATION")
    private fun verifyPackage(context: Context, apk: File, expectedVersion: String) {
        val pm = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val installed = pm.getPackageInfo(context.packageName, flags)
        val candidate = pm.getPackageArchiveInfo(apk.absolutePath, flags) ?: error("Invalid APK")
        check(candidate.packageName == installed.packageName && candidate.versionName == expectedVersion &&
            candidate.longVersionCode > installed.longVersionCode) { "APK identity or version mismatch" }
        val installedSigners = installed.signingInfo?.apkContentsSigners.orEmpty().toSet()
        val candidateSigners = candidate.signingInfo?.apkContentsSigners.orEmpty().toSet()
        check(installedSigners.isNotEmpty() && installedSigners == candidateSigners) { "APK signer mismatch" }
    }

    private fun <T> fetch(start: URI, hosts: Set<String>, accept: String, read: (InputStream) -> T): T {
        var url = start
        repeat(5) {
            if (url.scheme != "https" || url.host !in hosts || url.rawUserInfo != null ||
                (url.port != -1 && url.port != 443)) throw IOException("Invalid update host")
            val connection = url.toURL().openConnection() as HttpsURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 12_000
                connection.readTimeout = 20_000
                connection.setRequestProperty("Accept", accept)
                connection.setRequestProperty("User-Agent", "openBOOX/" + BuildConfig.VERSION_NAME)
                when (connection.responseCode) {
                    200 -> return connection.inputStream.use(read)
                    301, 302, 303, 307, 308 -> {
                        val target = connection.getHeaderField("Location") ?: throw IOException("Missing redirect")
                        url = url.resolve(target)
                    }
                    else -> throw IOException("Update server unavailable")
                }
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Too many redirects")
    }

    private fun InputStream.copyWithin(limit: Long, write: (ByteArray, Int) -> Unit): Long {
        val buffer = ByteArray(32 * 1024)
        var transferred = 0L
        while (true) {
            val count = read(buffer)
            if (count < 0) return transferred
            transferred += count
            if (transferred > limit) throw IOException("Update response exceeds limit")
            write(buffer, count)
        }
    }

    private fun version(label: String): Version? {
        val parts = VERSION.matchEntire(label)?.groupValues ?: return null
        val major = parts[1].toIntOrNull() ?: return null
        val minor = parts[2].toIntOrNull() ?: return null
        val patch = parts[3].toIntOrNull() ?: return null
        return Version(major, minor, patch)
    }

    fun verifiedApk(context: Context) = File(context.cacheDir, "openboox-update.apk")

    private val VERSION = Regex("""(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)""")
    private val DIGEST = Regex("sha256:[0-9a-f]{64}", RegexOption.IGNORE_CASE)
}
