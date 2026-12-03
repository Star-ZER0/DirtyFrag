/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.wear.dirtyfrag;

import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Dependency-free host tests; compiled and run only by GitHub Actions. */
public final class KernelSupportTest {
    private static final String RELEASE = "5.15.137-android14-11-maybe-dirty";
    private static final String VERSION = "#1 SMP PREEMPT Thu Jan 1 00:00:00 UTC 1970";
    private static int checks;

    public static void main(String[] args) throws Exception {
        List<String> listed = Files.readAllLines(Path.of(args[0]), StandardCharsets.UTF_8);
        expect(KernelSupport.SUPPORTED, RELEASE, VERSION, listed);
        expect(KernelSupport.UNVERIFIED, "5.15.138-android14-11-maybe-dirty", VERSION, listed);
        expect(KernelSupport.UNVERIFIED, RELEASE, VERSION + " changed", listed);
        expect(KernelSupport.UNVERIFIED, RELEASE, VERSION, Collections.emptyList());
        expect(KernelSupport.UNVERIFIED, RELEASE, VERSION, Arrays.asList("# comment", "invalid"));
        expect(KernelSupport.SUPPORTED, RELEASE, VERSION, Collections.singletonList(
                "Linux another-host " + RELEASE + " " + VERSION + " aarch64"));

        // A listed uname must never override the exact shipped-KMI filter.
        String wrongKmi = "5.15.137-android15-11-maybe-dirty";
        expect(KernelSupport.UNSUPPORTED_KMI, wrongKmi, VERSION, Collections.singletonList(
                "Linux localhost " + wrongKmi + " " + VERSION + " armv8l Toybox"));
        expect(KernelSupport.UNSUPPORTED_KMI, "5.4.0-android11-1", VERSION, listed);
        expect(KernelSupport.UNSUPPORTED_KMI, "5.15.137", VERSION, listed);
        expect(KernelSupport.UNSUPPORTED_KMI, "not-a-release", VERSION, listed);
        expect(KernelSupport.UNSUPPORTED_KMI, null, VERSION, listed);

        // Keep the UI filter covered for every module actually shipped in the tree.
        try (DirectoryStream<Path> modules = Files.newDirectoryStream(Path.of(args[1]), "dfroot-*.ko")) {
            int count = 0;
            for (Path module : modules) {
                String name = module.getFileName().toString();
                String kmi = name.substring("dfroot-".length(), name.length() - ".ko".length());
                String[] fields = kmi.split("-", 2);
                expect(KernelSupport.UNVERIFIED, fields[1] + ".0-" + fields[0] + "-test",
                        VERSION, Collections.emptyList());
                count++;
            }
            if (count != 8) throw new AssertionError("Expected all 8 shipped KMI modules, got " + count);
        }
        System.out.println("Kernel support tests passed: " + checks + " checks");
    }

    private static void expect(KernelSupport expected, String release, String version,
                               Iterable<String> listed) {
        KernelSupport actual = KernelSupport.detect(release, version, listed);
        if (actual != expected) {
            throw new AssertionError(release + " / " + version + ": expected " + expected + ", got " + actual);
        }
        checks++;
    }
}
