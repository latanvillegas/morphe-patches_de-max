package org.ungoogled.patches.samsunggallery

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object SamsungGalleryConstants {
    /**
     * Samsung Gallery ships inside One UI (/system/priv-app/SamsungGallery2018) and updates from the Galaxy Store as
     * a single APK. Pin explicit app versions because R8 may rename classes between builds.
     */
    val COMPATIBILITY_SAMSUNG_GALLERY = Compatibility(
        name = "Samsung Gallery",
        packageName = "com.sec.android.gallery3d",
        apkFileType = ApkFileType.APK,
        appIconColor = 0xF0466E,
        targets = listOf(
            AppTarget(version = "16.0.00.40", minSdk = 30),
            AppTarget(version = "15.9.01.7"),
        ),
    )
}
