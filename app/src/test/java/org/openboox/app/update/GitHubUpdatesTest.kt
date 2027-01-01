package org.openboox.app.update

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class GitHubUpdatesTest {
    @Test
    fun picksNewestStableOpenBooxReleaseInSharedFeed() {
        val feed = JSONArray().put(release("0.3.8"))
            .put(release("0.3.10"))
            .put(release("9.0.0").put("tag_name", "other-tool-v9.0.0"))
            .put(release("1.0.0").put("prerelease", true))
            .put(release("2.0.0").put("draft", true))
        assertEquals("0.3.10", GitHubUpdates.newestRelease(feed, GitHubUpdates.Version(0, 3, 5))?.label)
        assertNull(GitHubUpdates.newestRelease(feed, GitHubUpdates.Version(0, 3, 10)))
    }

    @Test
    fun ignoresReleaseAssetsWithAnExternalUrlOrNoDigest() {
        val external = release("0.4.0", "https://example.com/openBOOX-0.4.0.apk")
        val missingDigest = release("0.3.1", digest = "")
        val feed = JSONArray().put(external).put(missingDigest).put(release("0.3.0"))
        assertEquals("0.3.0", GitHubUpdates.newestRelease(feed, GitHubUpdates.Version(0, 2, 22))?.label)
        assertNull(GitHubUpdates.newestRelease(JSONArray().put(external), GitHubUpdates.Version(0, 2, 22)))
    }

    private fun release(
        label: String,
        url: String = "https://github.com/Kilowatt-W/kw-releases/releases/download/openboox-v" +
            label + "/openBOOX-" + label + ".apk",
        digest: String = "sha256:" + "ab".repeat(32),
    ): JSONObject =
        JSONObject().put("tag_name", "openboox-v" + label).put("assets", JSONArray().put(
            JSONObject().put("name", "openBOOX-" + label + ".apk").put("state", "uploaded")
                .put("size", 48).put("digest", digest).put("browser_download_url", url),
        ))
}
