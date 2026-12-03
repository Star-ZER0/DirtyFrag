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
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Durable, rotating storage for the five most recent run logs. */
final class RunLog {
    private static final String TAG = "dfroot";
    static final String CURRENT_FILE_NAME = "weardirtyfrag-jailbreak-log.log";
    private static final String LEGACY_FILE_NAME = "last_run.log";
    private static final int MAX_LOGS = 5;

    private RunLog() {}

    /** Rotate older logs and start a fresh current log before a new attempt. */
    static synchronized void beginRun(Context context) {
        File directory = logDirectory(context);
        migrateLegacyLog(directory);
        for (int index = MAX_LOGS - 1; index >= 1; index--) {
            File source = fileForIndex(directory, index - 1);
            File destination = fileForIndex(directory, index);
            if (source.isFile()) {
                try {
                    Files.move(
                            source.toPath(),
                            destination.toPath(),
                            StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException e) {
                    Log.e(TAG, "rotate run log failed: " + source.getName(), e);
                }
            }
        }
        try (FileOutputStream output = new FileOutputStream(fileForIndex(directory, 0), false)) {
            output.getFD().sync();
        } catch (IOException e) {
            Log.e(TAG, "start run log failed", e);
        }
    }

    /** Append one report chunk and force it to stable storage before returning. */
    static synchronized void append(Context context, String text) {
        append(context, CURRENT_FILE_NAME, text);
    }

    static synchronized void append(Context context, String fileName, String text) {
        if (text == null || text.isEmpty()) return;
        File file = fileForName(context, fileName);
        if (file == null) {
            Log.e(TAG, "refusing unknown run log name: " + fileName);
            return;
        }
        try (FileOutputStream output = new FileOutputStream(file, true)) {
            output.write(text.getBytes(StandardCharsets.UTF_8));
            if (!text.endsWith("\n")) output.write('\n');
            output.flush();
            output.getFD().sync();
        } catch (IOException e) {
            Log.e(TAG, "append run log failed", e);
        }
    }

    static synchronized List<String> recentFileNames(Context context) {
        File directory = logDirectory(context);
        migrateLegacyLog(directory);
        List<String> names = new ArrayList<>();
        for (int index = 0; index < MAX_LOGS; index++) {
            File file = fileForIndex(directory, index);
            if (file.isFile() && file.length() > 0) names.add(file.getName());
        }
        return Collections.unmodifiableList(names);
    }

    static synchronized String read(Context context, String fileName) {
        File file = fileForName(context, fileName);
        if (file == null || !file.isFile()) return "";
        try {
            return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Log.e(TAG, "read run log failed: " + fileName, e);
            return "";
        }
    }

    private static File fileForName(Context context, String fileName) {
        File directory = logDirectory(context);
        for (int index = 0; index < MAX_LOGS; index++) {
            File candidate = fileForIndex(directory, index);
            if (candidate.getName().equals(fileName)) return candidate;
        }
        return null;
    }

    private static File fileForIndex(File directory, int index) {
        String name = index == 0 ? CURRENT_FILE_NAME : CURRENT_FILE_NAME + index;
        return new File(directory, name);
    }

    private static void migrateLegacyLog(File directory) {
        File legacy = new File(directory, LEGACY_FILE_NAME);
        File current = fileForIndex(directory, 0);
        if (!legacy.isFile()) return;
        if (legacy.length() == 0) {
            legacy.delete();
            return;
        }
        if (current.exists()) {
            legacy.delete();
            return;
        }
        for (int index = 1; index < MAX_LOGS; index++) {
            if (fileForIndex(directory, index).exists()) {
                legacy.delete();
                return;
            }
        }
        try {
            Files.move(legacy.toPath(), current.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Log.e(TAG, "migrate legacy run log failed", e);
        }
    }

    private static File logDirectory(Context context) {
        Context deContext = context.createDeviceProtectedStorageContext();
        File directory = deContext.getFilesDir();
        if (!directory.exists() && !directory.mkdirs() && !directory.isDirectory()) {
            Log.e(TAG, "create run log directory failed: " + directory);
        }
        return directory;
    }
}
