/* SPDX-License-Identifier: GPL-2.0-only */
/*
 * Launcher for the DMC vault harness.
 *
 * VaultKeeperService.getPackageName() in services.jar authorises a caller whose process name
 * is "system_server" - it obtains that name from libvkjni's nativeGetProcessName(pid), which
 * opens /proc/<pid>/cmdline. Anything else has to be a platform-signed app that ActivityManager
 * knows about, which a helper we build can never be. execve lets us choose argv[0], so the
 * helper announces itself the way the vendor service already expects, instead of injecting code
 * into system_server to borrow its identity.
 *
 *   df-d2-launch <jar> <status|authorize> <uid> [argv0]
 */
#include <stdio.h>
#include <unistd.h>
#include <errno.h>

/* 32-bit (armv8l) userspace has no app_process64; the ABI-specific binary
 * comes first, the generic wrapper second (it exists on all Androids). */
static const char *APP_PROCESS_CANDIDATES[] = {
#if defined(__LP64__)
    "/system/bin/app_process64",
#else
    "/system/bin/app_process32",
#endif
    "/system/bin/app_process",
};

static const char *find_app_process(void) {
    for (size_t i = 0; i < sizeof(APP_PROCESS_CANDIDATES) / sizeof(APP_PROCESS_CANDIDATES[0]); i++) {
        if (access(APP_PROCESS_CANDIDATES[i], X_OK) == 0)
            return APP_PROCESS_CANDIDATES[i];
    }
    return APP_PROCESS_CANDIDATES[0];
}

int main(int argc, char **argv) {
    if (argc < 4) {
        fprintf(stderr, "usage: %s <jar> <status|authorize> <uid> [argv0]\n", argv[0]);
        return 2;
    }

    char class_path[4096];
    if (snprintf(class_path, sizeof(class_path), "-Djava.class.path=%s", argv[1])
            >= (int)sizeof(class_path)) {
        fprintf(stderr, "jar path does not fit\n");
        return 2;
    }

    char *args[] = {
        /* argv[argc] is NULL by definition, so this falls back when no name was given. */
        argv[4] ? argv[4] : (char *)"system_server",
        class_path,
        (char *)"/system/bin",
        (char *)"df.d2.Harness",
        argv[2],
        (char *)"--uid",
        argv[3],
        NULL,
    };

    const char *app_process = find_app_process();
    execv(app_process, args);
    perror("execv app_process");
    return 1;
}
