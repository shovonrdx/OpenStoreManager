package com.openstore.manager.data.catalog

import com.openstore.manager.domain.model.FossAppEntry
import com.openstore.manager.domain.model.FossCategory

/**
 * Curated directory of verified FOSS Android applications sourced from
 * https://github.com/offa/android-foss with official GitHub Releases.
 */
object FossCatalog {

    val APPS: List<FossAppEntry> = listOf(
        // 1. Dialer / Phone
        FossAppEntry(
            id = "fossify-phone",
            name = "Fossify Phone",
            category = FossCategory.DIALER,
            packageName = "org.fossify.phone",
            githubOwner = "FossifyOrg",
            githubRepo = "Phone",
            shortDescription = "Clean, privacy-first open-source dialer with call blocking, speed dial, and zero telemetry.",
            license = "GPL-3.0",
            iconGlyph = "PH",
            stockEquivalents = listOf(
                "com.google.android.dialer",
                "com.samsung.android.dialer",
                "com.android.dialer",
                "com.oneplus.dialer",
                "com.asus.contacts"
            ),
            requiredPermissions = listOf(
                "android.permission.CALL_PHONE",
                "android.permission.READ_PHONE_STATE",
                "android.permission.READ_CALL_LOG",
                "android.permission.WRITE_CALL_LOG",
                "android.permission.READ_CONTACTS"
            ),
            preferredAssetRegex = "(?i).*foss.*\\.apk$|(?i).*release.*\\.apk$|.*\\.apk$"
        ),
        FossAppEntry(
            id = "koler",
            name = "Koler",
            category = FossCategory.DIALER,
            packageName = "com.chooloo.www.koler",
            githubOwner = "Chooloo",
            githubRepo = "koler",
            shortDescription = "Minimal gesture-driven dialer featuring swipe-to-call and clean call history.",
            license = "GPL-3.0",
            iconGlyph = "KL",
            stockEquivalents = listOf(
                "com.google.android.dialer",
                "com.samsung.android.dialer",
                "com.android.dialer"
            ),
            requiredPermissions = listOf(
                "android.permission.CALL_PHONE",
                "android.permission.READ_CALL_LOG",
                "android.permission.READ_CONTACTS"
            )
        ),

        // 2. SMS / Messaging
        FossAppEntry(
            id = "fossify-messages",
            name = "Fossify SMS Messenger",
            category = FossCategory.SMS,
            packageName = "org.fossify.messages",
            githubOwner = "FossifyOrg",
            githubRepo = "Messages",
            shortDescription = "Lightweight SMS/MMS messenger with scheduled messages, keyword blocking, and backups.",
            license = "GPL-3.0",
            iconGlyph = "SM",
            stockEquivalents = listOf(
                "com.google.android.apps.messaging",
                "com.samsung.android.messaging",
                "com.android.mms",
                "com.oneplus.mms"
            ),
            requiredPermissions = listOf(
                "android.permission.READ_SMS",
                "android.permission.SEND_SMS",
                "android.permission.RECEIVE_SMS",
                "android.permission.READ_CONTACTS"
            ),
            preferredAssetRegex = "(?i).*foss.*\\.apk$|.*\\.apk$"
        ),
        FossAppEntry(
            id = "quik-sms",
            name = "QUIK SMS",
            category = FossCategory.SMS,
            packageName = "dev.octoshrimpy.quik",
            githubOwner = "octoshrimpy",
            githubRepo = "quik",
            shortDescription = "Actively maintained open-source continuation of QKSMS with Material theming and dual-SIM support.",
            license = "GPL-3.0",
            iconGlyph = "QK",
            stockEquivalents = listOf(
                "com.google.android.apps.messaging",
                "com.samsung.android.messaging",
                "com.android.mms"
            ),
            requiredPermissions = listOf(
                "android.permission.READ_SMS",
                "android.permission.SEND_SMS",
                "android.permission.RECEIVE_SMS",
                "android.permission.READ_CONTACTS"
            )
        ),

        // 3. Contacts
        FossAppEntry(
            id = "fossify-contacts",
            name = "Fossify Contacts",
            category = FossCategory.CONTACTS,
            packageName = "org.fossify.contacts",
            githubOwner = "FossifyOrg",
            githubRepo = "Contacts",
            shortDescription = "Offline-capable contacts manager with VCF import/export, groups, and private local storage.",
            license = "GPL-3.0",
            iconGlyph = "CT",
            stockEquivalents = listOf(
                "com.google.android.contacts",
                "com.samsung.android.app.contacts",
                "com.android.contacts"
            ),
            requiredPermissions = listOf(
                "android.permission.READ_CONTACTS",
                "android.permission.WRITE_CONTACTS"
            ),
            preferredAssetRegex = "(?i).*foss.*\\.apk$|.*\\.apk$"
        ),
        FossAppEntry(
            id = "connect-you",
            name = "Connect You",
            category = FossCategory.CONTACTS,
            packageName = "com.bnyro.contacts",
            githubOwner = "you-apps",
            githubRepo = "ConnectYou",
            shortDescription = "Material You contacts & SMS companion designed with strict privacy defaults.",
            license = "GPL-3.0",
            iconGlyph = "CY",
            stockEquivalents = listOf(
                "com.google.android.contacts",
                "com.samsung.android.app.contacts"
            ),
            requiredPermissions = listOf(
                "android.permission.READ_CONTACTS",
                "android.permission.WRITE_CONTACTS"
            )
        ),

        // 4. Keyboards
        FossAppEntry(
            id = "heliboard",
            name = "HeliBoard",
            category = FossCategory.KEYBOARDS,
            packageName = "helium314.keyboard",
            githubOwner = "Helium314",
            githubRepo = "HeliBoard",
            shortDescription = "Privacy-conscious customizable AOSP/OpenBoard keyboard with zero internet permission.",
            license = "GPL-3.0",
            iconGlyph = "KB",
            stockEquivalents = listOf(
                "com.google.android.inputmethod.latin",
                "com.samsung.android.honeyboard",
                "com.miui.inputmethod",
                "com.touchtype.swiftkey"
            ),
            preferredAssetRegex = "(?i).*release\\.apk$|.*\\.apk$"
        ),
        FossAppEntry(
            id = "florisboard",
            name = "FlorisBoard",
            category = FossCategory.KEYBOARDS,
            packageName = "dev.patrickgold.florisboard",
            githubOwner = "florisboard",
            githubRepo = "florisboard",
            shortDescription = "Modern open-source keyboard with clipboard manager, custom themes, and modular extensions.",
            license = "Apache-2.0",
            iconGlyph = "FB",
            stockEquivalents = listOf(
                "com.google.android.inputmethod.latin",
                "com.samsung.android.honeyboard"
            )
        ),

        // 5. File Manager
        FossAppEntry(
            id = "material-files",
            name = "Material Files",
            category = FossCategory.FILE_MANAGER,
            packageName = "me.zhanghai.android.files",
            githubOwner = "zhanghai",
            githubRepo = "MaterialFiles",
            shortDescription = "Fast open-source file manager supporting SFTP, SMB, WebDAV, archives, and Linux permissions.",
            license = "GPL-3.0",
            iconGlyph = "MF",
            stockEquivalents = listOf(
                "com.google.android.apps.nbu.files",
                "com.sec.android.app.myfiles",
                "com.mi.android.globalFileexplorer",
                "com.coloros.filemanager"
            ),
            specialAppOps = mapOf("MANAGE_EXTERNAL_STORAGE" to "allow")
        ),
        FossAppEntry(
            id = "fossify-file-manager",
            name = "Fossify File Manager",
            category = FossCategory.FILE_MANAGER,
            packageName = "org.fossify.filemanager",
            githubOwner = "FossifyOrg",
            githubRepo = "File-Manager",
            shortDescription = "Minimal local file browser with storage analysis, compression, and zero ads.",
            license = "GPL-3.0",
            iconGlyph = "FM",
            stockEquivalents = listOf(
                "com.google.android.apps.nbu.files",
                "com.sec.android.app.myfiles",
                "com.mi.android.globalFileexplorer"
            ),
            specialAppOps = mapOf("MANAGE_EXTERNAL_STORAGE" to "allow"),
            preferredAssetRegex = "(?i).*foss.*\\.apk$|.*\\.apk$"
        ),

        // 6. Music Player
        FossAppEntry(
            id = "auxio",
            name = "Auxio",
            category = FossCategory.MUSIC_PLAYER,
            packageName = "org.oxycblt.auxio",
            githubOwner = "OxygenCobalt",
            githubRepo = "Auxio",
            shortDescription = "High-precision offline music player built on Media3/ExoPlayer with ReplayGain and fast indexing.",
            license = "GPL-3.0",
            iconGlyph = "AX",
            stockEquivalents = listOf(
                "com.google.android.apps.youtube.music",
                "com.sec.android.app.music",
                "com.miui.player"
            ),
            requiredPermissions = listOf("android.permission.READ_MEDIA_AUDIO")
        ),
        FossAppEntry(
            id = "gramophone",
            name = "Gramophone",
            category = FossCategory.MUSIC_PLAYER,
            packageName = "org.akanework.gramophone",
            githubOwner = "FoedusProgramme",
            githubRepo = "Gramophone",
            shortDescription = "Clean Material 3 local music player with synced LRC lyrics and audiophile playback.",
            license = "GPL-3.0",
            iconGlyph = "GR",
            stockEquivalents = listOf(
                "com.google.android.apps.youtube.music",
                "com.sec.android.app.music",
                "com.miui.player"
            ),
            requiredPermissions = listOf("android.permission.READ_MEDIA_AUDIO")
        ),

        // 7. YouTube / Media
        FossAppEntry(
            id = "newpipe",
            name = "NewPipe",
            category = FossCategory.YOUTUBE_MEDIA,
            packageName = "org.schabi.newpipe",
            githubOwner = "TeamNewPipe",
            githubRepo = "NewPipe",
            shortDescription = "Lightweight privacy-friendly YouTube frontend with background play, PiP, and offline downloads.",
            license = "GPL-3.0",
            iconGlyph = "NP",
            stockEquivalents = listOf(
                "com.google.android.youtube"
            )
        ),
        FossAppEntry(
            id = "libretube",
            name = "LibreTube",
            category = FossCategory.YOUTUBE_MEDIA,
            packageName = "com.github.libretube",
            githubOwner = "libre-tube",
            githubRepo = "LibreTube",
            shortDescription = "Alternative Material 3 YouTube client powered by Piped with SponsorBlock and DeArrow.",
            license = "GPL-3.0",
            iconGlyph = "LT",
            stockEquivalents = listOf(
                "com.google.android.youtube"
            )
        ),
        FossAppEntry(
            id = "next-player",
            name = "Next Player",
            category = FossCategory.YOUTUBE_MEDIA,
            packageName = "dev.anilbeesetti.nextplayer",
            githubOwner = "anilbeesetti",
            githubRepo = "nextplayer",
            shortDescription = "Native Android video player with hardware decoding, gesture controls, and subtitle styling.",
            license = "GPL-3.0",
            iconGlyph = "NX",
            stockEquivalents = listOf(
                "com.samsung.android.video",
                "com.miui.videoplayer"
            ),
            requiredPermissions = listOf("android.permission.READ_MEDIA_VIDEO")
        ),

        // 8. Browser
        FossAppEntry(
            id = "cromite",
            name = "Cromite",
            category = FossCategory.BROWSER,
            packageName = "org.cromite.cromite",
            githubOwner = "uazo",
            githubRepo = "cromite",
            shortDescription = "Hardened Chromium fork with built-in adblocking, anti-fingerprinting, and Bromite privacy patches.",
            license = "GPL-3.0",
            iconGlyph = "CR",
            stockEquivalents = listOf(
                "com.android.chrome",
                "com.sec.android.app.sbrowser",
                "com.mi.globalbrowser",
                "com.heytap.browser"
            ),
            preferredAssetRegex = "(?i).*arm64.*ChromePublic\\.apk$|(?i).*ChromePublic\\.apk$|.*\\.apk$"
        ),
        FossAppEntry(
            id = "einkbro",
            name = "EinkBro",
            category = FossCategory.BROWSER,
            packageName = "info.plateaukao.einkbro",
            githubOwner = "plateaukao",
            githubRepo = "browser",
            shortDescription = "Fast minimal Android browser with reader mode, EPUB export, and distraction-free toolbar.",
            license = "MIT",
            iconGlyph = "EB",
            stockEquivalents = listOf(
                "com.android.chrome",
                "com.sec.android.app.sbrowser"
            )
        ),

        // 9. Gallery
        FossAppEntry(
            id = "fossify-gallery",
            name = "Fossify Gallery",
            category = FossCategory.GALLERY,
            packageName = "org.fossify.gallery",
            githubOwner = "FossifyOrg",
            githubRepo = "Gallery",
            shortDescription = "Offline photo & video gallery with built-in editor, recycle bin, EXIF inspector, and folder locking.",
            license = "GPL-3.0",
            iconGlyph = "GL",
            stockEquivalents = listOf(
                "com.google.android.apps.photos",
                "com.sec.android.gallery3d",
                "com.miui.gallery",
                "com.oneplus.gallery"
            ),
            requiredPermissions = listOf(
                "android.permission.READ_MEDIA_IMAGES",
                "android.permission.READ_MEDIA_VIDEO"
            ),
            preferredAssetRegex = "(?i).*foss.*\\.apk$|.*\\.apk$"
        ),
        FossAppEntry(
            id = "aves-libre",
            name = "Aves Libre",
            category = FossCategory.GALLERY,
            packageName = "deckers.thibault.aves.libre",
            githubOwner = "deckerst",
            githubRepo = "aves",
            shortDescription = "Metadata-rich gallery handling RAW, SVG, GeoTIFF, motion photos, and map-based browsing.",
            license = "MPL-2.0",
            iconGlyph = "AV",
            stockEquivalents = listOf(
                "com.google.android.apps.photos",
                "com.sec.android.gallery3d",
                "com.miui.gallery"
            ),
            preferredAssetRegex = "(?i).*libre.*\\.apk$|.*\\.apk$"
        ),

        // 10. Notes
        FossAppEntry(
            id = "fossify-notes",
            name = "Fossify Notes",
            category = FossCategory.NOTES,
            packageName = "org.fossify.notes",
            githubOwner = "FossifyOrg",
            githubRepo = "Notes",
            shortDescription = "Instant plain-text & checklist notes with home-screen widgets and zero cloud lock-in.",
            license = "GPL-3.0",
            iconGlyph = "NT",
            stockEquivalents = listOf(
                "com.google.android.keep",
                "com.samsung.android.app.notes",
                "com.miui.notes",
                "com.oneplus.note"
            ),
            preferredAssetRegex = "(?i).*foss.*\\.apk$|.*\\.apk$"
        ),
        FossAppEntry(
            id = "markor",
            name = "Markor",
            category = FossCategory.NOTES,
            packageName = "net.gsantner.markor",
            githubOwner = "gsantner",
            githubRepo = "markor",
            shortDescription = "Versatile offline Markdown, todo.txt, and QuickNote editor stored as standard local files.",
            license = "Apache-2.0",
            iconGlyph = "MK",
            stockEquivalents = listOf(
                "com.google.android.keep",
                "com.samsung.android.app.notes",
                "com.miui.notes"
            )
        )
    )

    fun byCategory(category: FossCategory): List<FossAppEntry> =
        APPS.filter { it.category == category }
}
