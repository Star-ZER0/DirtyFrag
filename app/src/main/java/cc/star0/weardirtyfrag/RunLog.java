/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Durable append-only storage for the current and interrupted run log. */
final class RunLog {
    private static final String TAG = "dfroot";
    private static final String FILE_NAME = "last_run.log";

    private RunLog() {}

    static void reset(Context context) {
        File file = fileFor(context);
        try (FileOutputStream output = new FileOutputStream(file, false)) {
            output.getFD().sync();
        } catch (IOException e) {
            Log.e(TAG, "reset run log failed", e);
        }
    }

    /** Append one report chunk and force it to stable storage before returning. */
    static void append(Context context, String text) {
        if (text == null || text.isEmpty()) return;
        try (FileOutputStream output = new FileOutputStream(fileFor(context), true)) {
            output.write(text.getBytes(StandardCharsets.UTF_8));
            if (!text.endsWith("\n")) output.write('\n');
            output.flush();
            output.getFD().sync();
        } catch (IOException e) {
            Log.e(TAG, "append run log failed", e);
        }
    }

    private static File fileFor(Context context) {
        Context deContext = context.createDeviceProtectedStorageContext();
        File directory = deContext.getFilesDir();
        if (!directory.exists() && !directory.mkdirs() && !directory.isDirectory()) {
            Log.e(TAG, "create run log directory failed: " + directory);
        }
        return new File(directory, FILE_NAME);
    }
}
