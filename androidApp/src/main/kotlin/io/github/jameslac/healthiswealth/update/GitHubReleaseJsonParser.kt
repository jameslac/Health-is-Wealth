package io.github.jameslac.healthiswealth.update

import io.github.jameslac.healthiswealth.core.domain.OpenPullRequestInfo
import io.github.jameslac.healthiswealth.core.domain.RawGitHubRelease
import io.github.jameslac.healthiswealth.core.domain.ReleaseAsset
import io.github.jameslac.healthiswealth.core.domain.ReleaseCandidate
import io.github.jameslac.healthiswealth.core.domain.ReleaseVersionParser
import org.json.JSONArray
import org.json.JSONObject

internal object GitHubReleaseJsonParser {
    fun parseLatestStableRelease(rawJson: String, owner: String, repo: String): ReleaseCandidate? {
        val root = JSONObject(rawJson)
        val tagName = root.optString("tag_name")
        val releasePageUrl = root.optString("html_url")
        val assets = parseAssets(root.optJSONArray("assets"))
        return ReleaseVersionParser.buildReleaseCandidate(
            tagName = tagName,
            releasePageUrl = releasePageUrl,
            assets = assets,
            owner = owner,
            repo = repo
        )
    }

    fun parseOpenPullRequests(rawJson: String): List<OpenPullRequestInfo> {
        val array = JSONArray(rawJson)
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index)
                val number = item?.optInt("number", 0) ?: 0
                if (item != null && number >= 1) {
                    val head = item.optJSONObject("head")
                    add(
                        OpenPullRequestInfo(
                            number = number,
                            title = item.optString("title"),
                            headBranch = head?.optString("ref").orEmpty(),
                            headSha = head?.optString("sha").orEmpty(),
                            isDraft = item.optBoolean("draft", false)
                        )
                    )
                }
            }
        }
    }

    fun parseReleasesList(rawJson: String): List<RawGitHubRelease> {
        val array = JSONArray(rawJson)
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index)
                if (item != null) {
                    add(
                        RawGitHubRelease(
                            tagName = item.optString("tag_name"),
                            releaseName = item.optString("name"),
                            releaseBody = item.optString("body"),
                            releasePageUrl = item.optString("html_url"),
                            isDraft = item.optBoolean("draft", false),
                            isPrerelease = item.optBoolean("prerelease", false),
                            assets = parseAssets(item.optJSONArray("assets"))
                        )
                    )
                }
            }
        }
    }

    private fun parseAssets(assetsJson: JSONArray?): List<ReleaseAsset> = buildList {
        if (assetsJson != null) {
            for (index in 0 until assetsJson.length()) {
                val item = assetsJson.optJSONObject(index)
                if (item != null) {
                    add(
                        ReleaseAsset(
                            name = item.optString("name"),
                            downloadUrl = item.optString("browser_download_url")
                        )
                    )
                }
            }
        }
    }
}
