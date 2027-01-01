package io.github.jameslac.healthiswealth

import java.io.File
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element

/**
 * Automated local-first security assertions against the source and AAR-merged Android manifests
 * plus backup / data-extraction XML policies (`AGENTS.md` Rule 9 & `SECURITY.md`).
 *
 * Verifies that neither first-party edits nor transitive library AAR manifests can silently
 * re-enable OS cloud backup, device-to-device data extraction, cleartext HTTP, exported content
 * providers, or broad package-visibility queries.
 */
class AndroidManifestSecurityTest {

    @Test
    fun sourceAndMergedManifestsEnforceBackupCleartextProviderAndQueryHardening() {
        val moduleDir = resolveAndroidAppDir()
        val sourceManifest = File(moduleDir, "src/main/AndroidManifest.xml")
        val mergedDebugManifest = File(
            moduleDir,
            "build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml"
        )
        val mergedReleaseManifest = File(
            moduleDir,
            "build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml"
        )

        assertTrue("Missing source AndroidManifest.xml", sourceManifest.isFile)
        assertTrue("Missing merged debug AndroidManifest.xml", mergedDebugManifest.isFile)
        assertTrue("Missing merged release AndroidManifest.xml", mergedReleaseManifest.isFile)

        val sourceDoc = parseXml(sourceManifest)
        val debugDoc = parseXml(mergedDebugManifest)
        val releaseDoc = parseXml(mergedReleaseManifest)

        listOf(
            "source" to sourceDoc,
            "mergedDebug" to debugDoc,
            "mergedRelease" to releaseDoc
        ).forEach { (label, doc) ->
            assertApplicationSecurityAttributes(label, doc)
            assertNoExportedContentProviders(label, doc)
        }

        assertZeroPackageQueries("source", sourceDoc)
        assertZeroPackageQueries("mergedRelease", releaseDoc)
        assertRestrictedPackageQueries("mergedDebug", debugDoc)

        val releaseApp = singleChildElement(releaseDoc.documentElement, "application")
        assertFalse(
            "Release manifest must never set android:debuggable=true",
            releaseApp.androidAttr("debuggable").equals("true", ignoreCase = true)
        )
        assertEquals(
            "31",
            singleChildElement(releaseDoc.documentElement, "uses-sdk").androidAttr("minSdkVersion")
        )
        assertOnlyMainActivityExportedInRelease(releaseApp)
    }

    @Test
    fun dataExtractionAndBackupXmlRulesExcludeAllLocalStorageDomains() {
        val moduleDir = resolveAndroidAppDir()
        val extractionFile = File(moduleDir, "src/main/res/xml/data_extraction_rules.xml")
        val backupFile = File(moduleDir, "src/main/res/xml/backup_rules.xml")

        assertTrue("Missing data_extraction_rules.xml", extractionFile.isFile)
        assertTrue("Missing backup_rules.xml", backupFile.isFile)

        val extractionDoc = parseXml(extractionFile)
        assertEquals(0, extractionDoc.getElementsByTagName("include").length)
        val cloudBackup = singleChildElement(extractionDoc.documentElement, "cloud-backup")
        val deviceTransfer = singleChildElement(extractionDoc.documentElement, "device-transfer")
        assertExcludesAllDomains("data_extraction_rules.xml <cloud-backup>", cloudBackup)
        assertExcludesAllDomains("data_extraction_rules.xml <device-transfer>", deviceTransfer)

        val backupDoc = parseXml(backupFile)
        assertEquals(0, backupDoc.getElementsByTagName("include").length)
        assertExcludesAllDomains("backup_rules.xml <full-backup-content>", backupDoc.documentElement)
    }

    private fun assertApplicationSecurityAttributes(label: String, doc: Document) {
        val app = singleChildElement(doc.documentElement, "application")
        assertEquals(
            "[$label] android:allowBackup must be false",
            "false",
            app.androidAttr("allowBackup")
        )
        assertEquals(
            "[$label] android:usesCleartextTraffic must be false",
            "false",
            app.androidAttr("usesCleartextTraffic")
        )
        assertEquals(
            "[$label] android:dataExtractionRules must point to @xml/data_extraction_rules",
            "@xml/data_extraction_rules",
            app.androidAttr("dataExtractionRules")
        )
        assertEquals(
            "[$label] android:fullBackupContent must point to @xml/backup_rules",
            "@xml/backup_rules",
            app.androidAttr("fullBackupContent")
        )
        assertTrue(
            "[$label] android:networkSecurityConfig must not enable cleartext overrides",
            app.androidAttr("networkSecurityConfig").isEmpty()
        )
    }

    private fun assertNoExportedContentProviders(label: String, doc: Document) {
        val providers = childElements(singleChildElement(doc.documentElement, "application"), "provider")
        assertTrue("[$label] Expected at least FileProvider in <application>", providers.isNotEmpty())
        for (provider in providers) {
            val name = provider.androidAttr("name")
            assertEquals(
                "[$label] ContentProvider '$name' must keep android:exported=false",
                "false",
                provider.androidAttr("exported")
            )
        }
    }

    private fun assertZeroPackageQueries(label: String, doc: Document) {
        val queriesElements = childElements(doc.documentElement, "queries")
        assertEquals(
            "[$label] Production manifest must not declare <queries> package visibility rules",
            0,
            queriesElements.size
        )
    }

    private fun assertRestrictedPackageQueries(label: String, doc: Document) {
        val queriesElements = childElements(doc.documentElement, "queries")
        for (queries in queriesElements) {
            assertEquals(
                "[$label] <queries> must not include broad <intent> visibility rules",
                0,
                childElements(queries, "intent").size
            )
            assertEquals(
                "[$label] <queries> must not include broad <provider> visibility rules",
                0,
                childElements(queries, "provider").size
            )
            val queriedPackages = childElements(queries, "package")
                .map { it.androidAttr("name") }
                .toSet()
            assertTrue(
                "[$label] Unexpected <queries> packages: $queriedPackages",
                ALLOWED_QUERIED_PACKAGES.containsAll(queriedPackages)
            )
        }
    }

    private fun assertOnlyMainActivityExportedInRelease(releaseApp: Element) {
        val exportedActivities = childElements(releaseApp, "activity")
            .filter { it.androidAttr("exported") == "true" }
            .map { it.androidAttr("name") }
        assertEquals(
            listOf("io.github.jameslac.healthiswealth.MainActivity"),
            exportedActivities
        )
    }

    private fun assertExcludesAllDomains(contextLabel: String, container: Element) {
        val excludedRootPathsByDomain = childElements(container, "exclude")
            .filter { it.getAttribute("path") == "." }
            .map { it.getAttribute("domain") }
            .toSet()
        assertEquals(
            "[$contextLabel] must exclude '.' across all local storage domains",
            REQUIRED_EXCLUDED_DOMAINS,
            excludedRootPathsByDomain
        )
    }

    private fun resolveAndroidAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        if (File(cwd, "src/main/AndroidManifest.xml").isFile) {
            return cwd
        }
        val nested = File(cwd, "androidApp")
        if (File(nested, "src/main/AndroidManifest.xml").isFile) {
            return nested
        }
        error("Unable to locate androidApp module directory from user.dir=${cwd.absolutePath}")
    }

    private fun parseXml(file: File): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        return factory.newDocumentBuilder().parse(file)
    }

    private fun Element.androidAttr(localName: String): String =
        getAttributeNS(ANDROID_NS, localName).ifEmpty { getAttribute("android:$localName") }

    private fun singleChildElement(parent: Element, tagName: String): Element {
        val matches = childElements(parent, tagName)
        assertEquals("Expected single <$tagName> under <${parent.tagName}>", 1, matches.size)
        return matches.single()
    }

    private fun childElements(parent: Element, tagName: String): List<Element> {
        val children = parent.childNodes
        return buildList {
            for (index in 0 until children.length) {
                val node = children.item(index)
                if (node is Element && node.tagName == tagName) {
                    add(node)
                }
            }
        }
    }

    companion object {
        private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

        private val ALLOWED_QUERIED_PACKAGES = setOf(
            "io.github.jameslac.healthiswealth",
            "io.github.jameslac.healthiswealth.debug"
        )

        private val REQUIRED_EXCLUDED_DOMAINS = setOf(
            "root",
            "file",
            "database",
            "sharedpref",
            "external"
        )
    }
}
