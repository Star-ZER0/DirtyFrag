/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.wear.dirtyfrag;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Distinguishes listed kernel builds from unverified builds and missing KMIs. */
public enum KernelSupport {
    SUPPORTED,
    UNVERIFIED,
    UNSUPPORTED_KMI;

    // Keep these exact GKI/kernel pairs aligned with the shipped dfroot-*.ko files.
    private static final Set<String> SUPPORTED_KMIS = new HashSet<>(Arrays.asList(
            "android12-5.10", "android13-5.10", "android13-5.15", "android14-5.15",
            "android14-6.1", "android15-6.6", "android16-6.12", "android17-6.18"));
    private static final Pattern KERNEL_PAIR = Pattern.compile("^(\\d+)\\.(\\d+)(?:[.\\-].*)?$");
    private static final Pattern GKI_LEVEL = Pattern.compile("-android(\\d+)(?:-|$)");
    // Ignore the hostname, userspace architecture and optional uname-tool suffix.
    // A listed build must still match both the full release and build version.
    private static final Pattern UNAME_LINE = Pattern.compile(
            "^Linux\\s+\\S+\\s+(\\S+)\\s+(.+?)\\s+(?:armv\\d+l|aarch64)(?:\\s+.*)?$");

    public static KernelSupport detect(String release, String version,
                                       Iterable<String> supportedUnameLines) {
        if (release == null) return UNSUPPORTED_KMI;
        Matcher pair = KERNEL_PAIR.matcher(release);
        Matcher gki = GKI_LEVEL.matcher(release);
        if (!pair.matches() || !gki.find()) return UNSUPPORTED_KMI;
        String kmi = "android" + gki.group(1) + "-" + pair.group(1) + "." + pair.group(2);
        if (!SUPPORTED_KMIS.contains(kmi)) return UNSUPPORTED_KMI;

        for (String line : supportedUnameLines) {
            Matcher uname = UNAME_LINE.matcher(line.trim());
            if (uname.matches() && release.equals(uname.group(1)) &&
                    uname.group(2).equals(version)) {
                return SUPPORTED;
            }
        }
        return UNVERIFIED;
    }
}
