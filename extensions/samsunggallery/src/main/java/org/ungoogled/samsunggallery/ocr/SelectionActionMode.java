package org.ungoogled.samsunggallery.ocr;

import android.util.Log;
import android.view.ActionMode;
import android.view.View;
import android.view.ViewParent;

/** Adapts DeepSky's vendor-specific text-selection mode to the public Android floating toolbar. */
public final class SelectionActionMode {
    private static final String TAG = "UA";
    private static final int SAMSUNG_FLOATING = 99;
    private static final boolean VENDOR_FLOATING_EXPOSED = vendorFloatingExposed();

    private SelectionActionMode() {
    }

    private static boolean vendorFloatingExposed() {
        try {
            return ActionMode.class.getField("SEM_TYPE_FLOATING").getInt(null) == SAMSUNG_FLOATING;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // The vendor field is absent or not exposed; use the documented Android API.
            return false;
        }
    }

    public static ActionMode start(ViewParent parent, View view, ActionMode.Callback callback, int requested) {
        int type = requested == SAMSUNG_FLOATING && !VENDOR_FLOATING_EXPOSED
                ? ActionMode.TYPE_FLOATING : requested;
        if (type != requested) Log.i(TAG, "OCR action mode: " + requested + " -> " + type);
        return parent.startActionModeForChild(view, callback, type);
    }
}
