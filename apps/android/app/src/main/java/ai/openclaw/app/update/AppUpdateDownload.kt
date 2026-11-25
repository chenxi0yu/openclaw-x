package ai.openclaw.app.update

private const val FALLBACK_APK_FILE_NAME = "openclaw-update.apk"

/**
 * True when the URL serves the package itself instead of a page that has to be visited.
 *
 * Both mirrors hand out release assets as `…/releases/download/<tag>/<name>.apk` and redirect
 * to a signed CDN URL that keeps the filename, so the in-app downloader can follow them
 * unattended. Anything else needs interactive input and stays a browser step.
 */
internal fun isDirectApkDownloadUrl(url: String): Boolean =
  url.startsWith("https://", ignoreCase = true) &&
    url.substringBefore('#').substringBefore('?').endsWith(".apk", ignoreCase = true)

/** The asset's own filename, kept to characters the update cache accepts. */
internal fun apkDownloadFileName(url: String): String =
  url
    .substringBefore('#')
    .substringBefore('?')
    .substringAfterLast('/', "")
    .takeIf { it.endsWith(".apk", ignoreCase = true) }
    ?.map { char -> if (char.isLetterOrDigit() || char in ".-_") char else '-' }
    ?.joinToString("")
    ?.takeIf(String::isNotBlank)
    ?: FALLBACK_APK_FILE_NAME
