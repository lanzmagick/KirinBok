package app.kirinbok.engine.extensions
import org.junit.Assert.assertThrows
import org.junit.Test
class ExtensionRuntimeGateTest {
    private fun sample(
        kind: ExtensionKind = ExtensionKind.ANIME,
        disabled: Boolean = false,
        androidDisabled: Boolean = false,
        trusted: Boolean = true,
        compatibility: ExtensionCompatibilityResult = ExtensionCompatibilityResult(ExtensionCompatibilityState.COMPATIBLE, null, listOf("sample.Source"), "16"),
    ) = InstalledExtensionInfo("sample.pkg", "Sample", kind, "16.1", 1L, "en", compatibility, disabled, androidDisabled, trusted, "Yuzono", "https://example.test/index.json", null)

    @Test fun matchingTrustedEnabledExtensionPasses() {
        ExtensionRuntimeGate.requireLoadable(sample(), ExtensionKind.ANIME)
    }
    @Test fun wrongRuntimeIsBlocked() {
        assertThrows(SecurityException::class.java) { ExtensionRuntimeGate.requireLoadable(sample(), ExtensionKind.MANGA) }
    }
    @Test fun disabledExtensionIsBlocked() {
        assertThrows(IllegalStateException::class.java) { ExtensionRuntimeGate.requireLoadable(sample(disabled = true), ExtensionKind.ANIME) }
    }
    @Test fun androidDisabledExtensionIsBlocked() {
        assertThrows(IllegalStateException::class.java) { ExtensionRuntimeGate.requireLoadable(sample(androidDisabled = true), ExtensionKind.ANIME) }
    }
    @Test fun untrustedExtensionIsBlocked() {
        assertThrows(SecurityException::class.java) { ExtensionRuntimeGate.requireLoadable(sample(trusted = false), ExtensionKind.ANIME) }
    }
    @Test fun incompatibleExtensionIsBlocked() {
        val incompatible = ExtensionCompatibilityResult(ExtensionCompatibilityState.INCOMPATIBLE, "Old API", emptyList(), "11")
        assertThrows(SecurityException::class.java) { ExtensionRuntimeGate.requireLoadable(sample(compatibility = incompatible), ExtensionKind.ANIME) }
    }
}