package org.ungoogled.patches.samsungphotoeditor

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object SamsungPhotoEditorConstants {
    /**
     * Photo Editor is a single APK from the Galaxy Store. Pin explicit versions because R8 may rename classes between
     * builds. Keep the highest supported version first so the version check suggests a build the device can run.
     */
    val COMPATIBILITY_SAMSUNG_PHOTO_EDITOR = Compatibility(
        name = "Samsung Photo Editor",
        packageName = "com.sec.android.mimage.photoretouching",
        apkFileType = ApkFileType.APK,
        appIconColor = 0xFE0053,
        targets = listOf(
            AppTarget(version = "3.9.04.6", minSdk = 35, description = "needs Android 15 or newer"),
            AppTarget(version = "3.7.21.3", minSdk = 35, description = "needs Android 15 or newer"),
            AppTarget(version = "3.4.14.63", minSdk = 33, description = "needs Android 13 or newer"),
        ),
    )
}
