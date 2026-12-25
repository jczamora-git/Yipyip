package com.jeizi.youprem.core.design

/**
 * Single authoritative Yipyip release version metadata mirrored from `app/build.gradle.kts`.
 * Ensures both standalone APKs and Kodok preview (which can retain a cached BuildConfig)
 * display the accurate Yipyip product version rather than a stale preview host version.
 */
object YipyipAppInfo {
    const val APP_NAME = "Yipyip"
    const val VERSION_NAME = "1.1.0"
    const val VERSION_CODE = 3
    const val APPLICATION_ID = "com.jeiziproductions.yipyip"
    const val REPOSITORY_URL = "https://github.com/jczamora-git/Yipyip"
}
