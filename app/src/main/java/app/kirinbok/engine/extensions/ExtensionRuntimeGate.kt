package app.kirinbok.engine.extensions

/** Mandatory preflight for future source bridges; it never loads a class by itself. */
object ExtensionRuntimeGate {
    fun requireLoadable(extension: InstalledExtensionInfo, expectedKind: ExtensionKind) {
        if (extension.kind != expectedKind) {
            throw SecurityException("This " + expectedKind.name.lowercase() + " runtime cannot load a " + extension.kind.name.lowercase() + " extension.")
        }
        if (extension.isDisabledInKirinBok) {
            throw IllegalStateException("This extension is disabled in KirinBok.")
        }
        if (extension.isDisabledInAndroid) {
            throw IllegalStateException("This extension is disabled in Android app settings.")
        }
        if (!extension.compatibility.isCompatible) {
            throw SecurityException(extension.compatibility.reason ?: "This extension is not compatible with KirinBok.")
        }
        if (!extension.isTrusted) {
            throw SecurityException("The installed extension signature is not trusted by an enabled repository.")
        }
    }
}
