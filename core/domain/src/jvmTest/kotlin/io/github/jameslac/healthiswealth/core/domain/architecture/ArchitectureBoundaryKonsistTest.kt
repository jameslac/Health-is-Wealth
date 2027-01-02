package io.github.jameslac.healthiswealth.core.domain.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Automated repository-wide architecture boundary tests (`AGENTS.md` Rule 9).
 *
 * Enforces `:core:domain` platform and UI purity, `:core:designsystem` decoupling, deterministic
 * synthetic demo generation, and module isolation boundaries for `:feature:*` and `:integrations:*`.
 */
class ArchitectureBoundaryKonsistTest {

    @Test
    fun `core domain production code has zero Android iOS Compose or outer-layer imports`() {
        val domainFiles = Konsist.scopeFromProduction(moduleName = "core/domain").files
        assertTrue(domainFiles.isNotEmpty(), "Expected non-empty :core:domain production scope.")

        val forbiddenImportPrefixes = listOf(
            "android.",
            "androidx.",
            "org.jetbrains.compose.",
            "platform.",
            "kotlinx.cinterop.",
            "io.ktor.",
            "app.cash.sqldelight.",
            "$ROOT_PKG.core.designsystem.",
            "$ROOT_PKG.core.data.",
            "$ROOT_PKG.core.database.",
            "$ROOT_PKG.core.network.",
            "$ROOT_PKG.core.security.",
            "$ROOT_PKG.feature.",
            "$ROOT_PKG.integrations.",
            "$ROOT_PKG.navigation.",
            "$ROOT_PKG.screens.",
            "$ROOT_PKG.settings.",
            "$ROOT_PKG.di.",
            "$ROOT_PKG.update."
        )

        domainFiles.assertFalse { file ->
            file.imports.any { importDecl ->
                forbiddenImportPrefixes.any { prefix -> importDecl.name.startsWith(prefix) }
            }
        }
    }

    @Test
    fun `core domain demo package never imports non-deterministic kotlin random`() {
        val demoFiles = Konsist
            .scopeFromProduction(moduleName = "core/domain")
            .files
            .filter { it.packagee?.name?.startsWith("$ROOT_PKG.core.domain.demo") == true }
        assertTrue(demoFiles.isNotEmpty(), "Expected non-empty :core:domain demo package.")

        demoFiles.assertFalse { file ->
            file.imports.any { it.name.startsWith("kotlin.random.") || it.name.startsWith("java.util.Random") }
        }
    }

    @Test
    fun `core designsystem production code remains decoupled from app shell data and integrations`() {
        val designSystemFiles = Konsist.scopeFromProduction(moduleName = "core/designsystem").files
        assertTrue(designSystemFiles.isNotEmpty(), "Expected non-empty :core:designsystem production scope.")

        val forbiddenPrefixes = listOf(
            "$ROOT_PKG.core.domain.",
            "$ROOT_PKG.core.data.",
            "$ROOT_PKG.core.database.",
            "$ROOT_PKG.core.network.",
            "$ROOT_PKG.core.security.",
            "$ROOT_PKG.feature.",
            "$ROOT_PKG.integrations.",
            "$ROOT_PKG.navigation.",
            "$ROOT_PKG.screens.",
            "$ROOT_PKG.settings.",
            "$ROOT_PKG.di."
        )

        designSystemFiles.assertFalse { file ->
            file.imports.any { importDecl ->
                forbiddenImportPrefixesMatch(importDecl.name, forbiddenPrefixes)
            }
        }
    }

    @Test
    fun `feature modules remain isolated from app shell demo fakes integrations raw database and sibling features`() {
        val featureFiles = Konsist
            .scopeFromProduction()
            .files
            .filter { it.moduleName.startsWith("feature/") }
        assertTrue(featureFiles.isNotEmpty(), "Expected non-empty :feature:* production scope.")

        val forbiddenAppAndDemoPrefixes = listOf(
            "$ROOT_PKG.integrations.",
            "$ROOT_PKG.core.database.",
            "$ROOT_PKG.core.domain.demo.",
            "$ROOT_PKG.navigation.",
            "$ROOT_PKG.screens.",
            "$ROOT_PKG.settings.",
            "$ROOT_PKG.di.",
            "$ROOT_PKG.update."
        )

        featureFiles.assertFalse { file ->
            val ownFeatureSlug = file.moduleName.removePrefix("feature/").substringBefore("/")
                .replace("-", "")
            file.imports.any { importDecl ->
                val name = importDecl.name
                forbiddenImportPrefixesMatch(name, forbiddenAppAndDemoPrefixes) ||
                    (
                        name.startsWith("$ROOT_PKG.feature.") &&
                            !name.removePrefix("$ROOT_PKG.feature.")
                                .substringBefore(".")
                                .replace("_", "")
                                .equals(ownFeatureSlug, ignoreCase = true)
                        )
            }
        }
    }

    @Test
    fun `integrations modules remain isolated from Compose UI features and sibling integrations`() {
        val integrationFiles = Konsist
            .scopeFromProduction()
            .files
            .filter { it.moduleName.startsWith("integrations/") }

        integrationFiles.assertFalse(strict = false) { file ->
            val ownIntegrationSlug = file.moduleName.removePrefix("integrations/").substringBefore("/")
                .replace("-", "")
            file.imports.any { importDecl ->
                val name = importDecl.name
                name.startsWith("androidx.compose.") ||
                    name.startsWith("org.jetbrains.compose.") ||
                    name.startsWith("$ROOT_PKG.core.designsystem.") ||
                    name.startsWith("$ROOT_PKG.feature.") ||
                    (
                        name.startsWith("$ROOT_PKG.integrations.") &&
                            !name.removePrefix("$ROOT_PKG.integrations.")
                                .substringBefore(".")
                                .replace("_", "")
                                .equals(ownIntegrationSlug, ignoreCase = true)
                        )
            }
        }
    }

    @Test
    fun `designsystem files drawing custom Canvas charts must declare explicit accessibility semantics`() {
        val canvasFiles = Konsist
            .scopeFromProduction(moduleName = "core/designsystem")
            .files
            .filter { file ->
                file.imports.any { it.name == "androidx.compose.foundation.Canvas" }
            }
        assertTrue(canvasFiles.isNotEmpty(), "Expected Canvas chart/micro-visual files in :core:designsystem.")

        canvasFiles.assertFalse { file ->
            file.imports.none { importDecl ->
                importDecl.name == "androidx.compose.ui.semantics.semantics" ||
                    importDecl.name == "androidx.compose.ui.semantics.clearAndSetSemantics"
            }
        }
    }

    private fun forbiddenImportPrefixesMatch(importName: String, prefixes: List<String>): Boolean =
        prefixes.any { prefix -> importName.startsWith(prefix) }

    companion object {
        private const val ROOT_PKG = "io.github.jameslac.healthiswealth"
    }
}
