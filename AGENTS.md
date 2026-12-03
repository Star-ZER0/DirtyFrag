# AGENTS.md

Instructions for coding agents working on this repository. Task-specific
maintainer instructions take precedence; when in doubt, make the smallest
coherent change that satisfies the request and preserve the nearest existing
implementation pattern.

## What this project is

WearDirtyFrag — the DirtyFrag fork, an ephemeral Android root utility driven by CVE-2026-43284 (kernel
page-cache write through AES-CBC ESP + splice). The app patches shellcode into
`libc++.so`'s page cache, the shellcode execs `insmod` for `dfroot.ko`, and the
kernel module launches `ksud` from the user's installed SU manager. Everything
is gone after reboot. The app is fully offline: it makes no internet
connections, and the only networking it performs is loopback UDP between
its own two sockets (the ESP-CBC kernel-bug mechanism) — the INTERNET
permission in the manifest exists solely because Android 10+ blocks INET
socket creation without it.

Fork lineage: upstream `mitschud/DirtyFrag` ← `diabl0w/DFRoot`. This fork
(`Star-ZER0/DirtyFrag`) adds the zh-Hans UI and the **armv8l (32-bit
userspace) support**. The Samsung download-mode (Odin/D2) writer that older
releases carried was removed in 1.26.

## Hard rules

- **License**: GPL-2.0-only. GPL-3.0 code may NEVER be copied, translated or
  linked into this tree — that includes the `novakin777/dfroot-xiaomi-watch-5`
  fork and the BakaSU manager source. Their *behaviour* may be studied; their
  code may not enter this repo. See README "License".
- **All compilation happens on GitHub Actions** (`.github/workflows/build.yml`).
  Do not build the APK, NDK targets, or host tests locally; the local machine
  has no Android SDK/NDK. CI also compiles and runs `tests/ko_select_test.c`.
- **Signing**: the repo's Actions secrets are `KEYSTORE_BASE64`,
  `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. The workflow decodes the
  keystore into `app/keystore.jks`; `app/build.gradle.kts` reads the passwords
  and alias from the environment (`KEYSTORE_FILE`, `KEYSTORE_PASSWORD`,
  `KEY_ALIAS`, `KEY_PASSWORD`) with `dirtyfrag` fallbacks for local runs.
  Never commit a keystore; `app/keystore.jks` is gitignored.
- **Commit cadence**: one concern per commit, imperative subject line, update
  this file in the same commit when the change alters a convention recorded
  here.
- **Version identity**: `versionCode`/`versionName` in `app/build.gradle.kts`
  are the source of truth. Release tags use `v<versionName>`; the Build
  workflow asks GitHub to generate release notes.
- **Package identity**: `applicationId`, `namespace`, and Java/Kotlin packages
  use `cc.star0.wear.dirtyfrag`; sources live under `cc/star0/wear/dirtyfrag`.
  Native app-data paths must use the same identity. If a package rename changes
  `lkm/dfroot.c`, refresh the committed modules from Actions artifacts as below.
- **Directories**: simplified Chinese resources live in `values-zh-rCN`.
  Native sources and committed kernel modules live in `app/src/main/jniLibs`.
  Despite its name, this is a CMake source tree, not a prebuilt JNI library
  source set; Gradle disables that scan and packages externalNativeBuild outputs.
- **Compose UI**: since ef29cea the watch interface is Wear Compose Material 3
  (`RootScreen.kt`, no XML layouts). Shared row modifiers live in
  `ListItems.kt` (`listItem()`); row height transformation requires the
  `TransformingLazyColumnItemScope` receiver — call
  `Modifier.transformedHeight(this, spec)` INSIDE the `item { }` scope.
  Log-window/scroll geometry quirks from the old `CardStackLayout` XML UI
  no longer apply.

## Architecture notes

### ABIs

- `arm64-v8a` — phones. Exploit chain: `/apex/com.android.runtime/bin/crash_dump64`,
  `/system/lib64/libc++.so`, vendor candidates under `/vendor/lib64/`,
  AArch64 shellcode in `app/src/main/jniLibs/libcxx.S`.
- `armeabi-v7a` — **armv8l devices** (64-bit kernel, 32-bit userspace, e.g.
  Samsung wearables). The app and every staged native binary run 32-bit; the
  kernel module stays aarch64 (`app/src/main/jniLibs/ko/*.ko`, built `ARCH=arm64`
  by the LKM jobs). 32-bit specifics:
  - `crash_dump32`, `/system/lib/libc++.so`, `/system/lib/libbase.so`,
    vendor candidates under `/vendor/lib/`.
  - `libcxx.S` assembles **two** blobs for `__arm__`: an ARM-state blob and a
    Thumb-state blob; `exp.c` picks one at runtime from the symbol `st_value`
    LSB reported by `elf_parser.c`. Branch encodings: ARM `B` (0xEA000000,
    PC = insn+8) and Thumb `B.W` T4 (0xF0009000 scatter, PC = insn+4), both
    computed in `exp.c`, both landing on `hook_off + 4`. **T4 scatter: mask
    the offset to its 25-bit field (`& 0x01FFFFFF`) before extracting
    S/I1/I2/imm10H/imm11.** Extracting from the sign-extended offset leaks
    sign-extension bits into the fields for negative distances — the jmpback
    encoded as -2 instead of -0x20902, init jumped to PC-2, slid through the
    blob tail into RELRO data and died with SEGV@0x0 ~1 s after the hook
    fired (found on grass, 1.23 diagnostic run).
  - **Both blobs must be in `.data`** (`libcxx32.S` opens with a `.data`
    directive): `setup()` `strncpy()`s the ko_target path into a slot inside
    each blob at startup. Assembled without a section directive the blobs
    land in `.text` and that write faults with SEGV_ACCERR (found on Xiaomi
    Watch 5: crash in `__strncpy_chk2` from `setup()` before the
    `=== setup ===` banner). `libcxx.S` already has `.data` — the arm64 side
    was never affected.
  - ARM32 is Thumb-2 by default in the NDK: first instructions can be 2 or 4
    bytes. `elf_parser.c` reads the full **4-byte window** at the hook site
    (the prologue plus the next halfword the 4-byte `B.W` branch destroys);
    `exp.c` replays the whole window from the blob before the jmpback, and
    rejects a site whose next halfword starts a 32-bit encoding (it cannot
    fit in the window) so the next hook candidate is tried. Never copy only
    the first 2 bytes of a 16-bit prologue — that skips the instruction the
    branch clobbers (real bug found on Xiaomi Watch 5, where both hook
    symbols are 16-bit Thumb prologues).
  - Thumb symbol addresses: `st_value` bit 0 is the Thumb state flag, NOT an
    address bit. `elf_parser.c` must mask it off (`st_value & ~1`) before the
    file-offset math; the thumb flag travels separately in the `is_thumb`
    out-param. An unmasked value yields an odd `hook_off`, and `patch_hook`
    then writes the branch at a misaligned odd position while the CPU enters
    at the even instruction address — every caller of the hooked function
    executes garbage (device rebooted via watchdog on Xiaomi Watch 5; the
    bootreason stays a plain "reboot" and pstore has no panic because the
    deaths are userspace SIGILL/SEGV, not kernel).
  - `splicehelper.c` syscall trampolines take the syscall number in `r7` and
    save/restore it (callee-saved per AAPCS). On ARM32, AAPCS passes only
    `r0`–`r3`: a 4-arg trampoline gets `nr` in `r3` (never on the stack), and
    a 7-arg trampoline (like `mysyscall6`) finds `a4`/`a5`/`nr` at
    `[sp,#0]/[sp,#4]/[sp,#8]` on entry, NOT deep in the caller's frame.
    Reading them from wrong offsets issues a bogus syscall number and dies
    with SIGSYS (signal 31) under any seccomp filter — found on grass, where
    `read_vendor`'s first `openat` killed crash_dump32 instantly. AArch64 is
    different: all args up to 8 fit in `x0`–`x7`, so `nr` arrives in a
    register (`x3`/`x6`) there.
  - Code caves are aligned to 4 bytes before use (`find_code_cave`).
  - `elf_parser.c` handles ELFCLASS32: the Thumb state of a hook symbol comes
    from `st_value & 1` (`*is_thumb` out-parameter), A32 BTI paddings
    (`0xE320F000/40/80/C0`) and Thumb BTI paddings (`0xF320F000/40/80/C0`)
    are skipped, and `_LARGEFILE64_SOURCE` is defined
    at the top of the file (and in `CMakeLists.txt`) so `lseek64`/`off64_t`
    resolve on bionic.
  - `exp.c` keeps a `HookShell` table: one AArch64 blob on arm64, the
    ARM-state and Thumb-state blobs from `libcxx32.S` on armeabi-v7a.
    `patch_hook()` emits the branch per shell (AArch64 `B` imm26, ARM `B`
    0xEA000000 with PC = insn+8, Thumb `B.W` T4 0xF0009000 with PC = insn+4),
    all landing on `hook_off + 4`.
  - `bootstrap.c` adopts the environment of `zygote64 zygote32 zygote`
    (whichever runs).
  - The kernel module must fit inside the chosen vendor file: `detect_ko_target()`
    checks `st_size >= ko size` before picking.
  - **Page-cache visibility is not guaranteed on 32-bit**: the bionic linker
    zero-extends a segment's tail beyond `p_filesz` with a per-process
    `memset` (on `MAP_PRIVATE`), so a patch written to the exec tail's file
    bytes can be invisible in processes that loaded the lib before the patch.
    `exp.c`'s `selfmap_check()` re-reads patched bytes via `/proc/self/mem`
    at the mapped vaddr and prints them ("selfmap shell/hook" log lines) —
    treat an all-zero read as the shellcode NOT visible and rethink the cave.
    The Thumb blob also leaves `/dev/dfp0..dfp4` step markers (entered /
    gate created / clone parent / execve insmod / replaying window); the
    poll table prints them live, so the app log shows the exact point of
    death at trigger time.
  - **Page-cache patches DECAY** (confirmed on grass, 1.23→1.24): an
    ESP-CBC patch lands as *clean* kernel pages — reclaimable. When the
    kernel drops one, the EROFS original reappears and the patch is gone.
    Init ran a half-decayed mix (hook patched, shellcode page evicted) and
    executed `.data.rel.ro` bytes as Thumb → SIGSEGV@0x0 → watchdog
    reboot; the ko glue decayed the same way before `insmod` read it.
    Countermeasures (keep them!): (1) the poll loop **check-then-patches**:
    preads prove decay (`page_differs`) before anything is re-landed — the
    shellcode cave + hook trampoline + spliced crash_dump32 page every
    10 ms tick, the ko via 4 page samples through the crash_dump bridge
    every 100 ms from 500 ms on. A check is preads; a re-land is one ESP
    write per 16-byte block. **NEVER re-land the ko unconditionally**: its
    ~844 helper spawns stall the loop ~2 s and the storm's own memory
    pressure decays the hook pages within ~500 ms (run 5 rebooted the
    watch exactly this way); while a ko re-land storm runs, `g_poke_fn`
    re-lands the hook pages every 64 blocks; (2) the blob is
    self-healing — checks `/dev/dfm0` (loaded → pass-through), retries
    insmod through a `/dev/dfg0` create/unlink gate on every hook call;
    (3) patched bytes are kept (`PatchRestore.shell_patched/tramp_blk`,
    `g_ko_patched`) so re-patching is verbatim; (4) `cleanup()` restores
    the original bytes (ko snapshot taken block-by-block during the first
    patch, crash_dump original pread before splicing) so the pages decay
    back to the pristine file.
    Never make a patch one-shot: anything that must survive until a *later*
    reader (insmod, hook call) has to be re-landed.

### SU manager

Any installed app that ships `libksud.so` in its `nativeLibraryDir` is offered
in the picker (`MainActivity.scanSuManagers()`); the check is dynamic, so new
KernelSU derivatives need no code change here. Verified target manager: the
BakaSU `wear_manager` branch build (Hanhanawa/BakaSU, Actions run 46272753567)
— its repacked APK carries `libksud.so` for `armeabi-v7a`, which is what a
32-bit app stages.

### Kernel modules

`app/src/main/jniLibs/ko/dfroot-<kmi>.ko` are committed prebuilts built from
`lkm/dfroot.c`. If that file changes, run the Build workflow, download the
`WearDirtyFrag-lkm-<kmi>` artifacts and drop them in that directory. Never edit the
`.ko` files directly.

### Package visibility (QUERY_ALL_PACKAGES)

`MainActivity.ensureQueryAllPackages()` runs on every `onCreate`, before the
SU manager pref is read. QUERY_ALL_PACKAGES is an install-time permission:
stock Android grants it silently and `requestPermissions()` auto-grants with
no dialog, but custom ROMs can revoke it behind an AppOp that
`checkSelfPermission()` still reports as granted. So the verdict is two-layer
(`hasPackageVisibility()`): the permission check, plus a functional probe —
if `getInstalledApplications(0)` returns only the app itself, visibility is
effectively off. When denied, the permission is requested once and a Toast
(`R.string.query_all_packages_denied`) is shown from
`onRequestPermissionsResult` if it stays denied. `onResume()` re-reads the SU
manager pref, so the picker refreshes after the request returns.

### Log parsing

`MainActivity` parses `ExploitRunner`'s English lines (`"app version: "`,
`"ERROR - "` markers) to localise and colour the log. Changing a line written
by `ExploitRunner` or the native code means checking `localizeLogLine()`
matches it still.

### Log persistence

`RunLog` stores run output immediately in device-protected storage, syncing
each report before it is forwarded to the UI. The current file is
`weardirtyfrag-jailbreak-log.log`; starting either a manual or boot-autorun
attempt rotates the current log through `.log1`…`.log4`, dropping the oldest.
These files must survive a reboot: the device can restart mid-run and the
current file is the only record of that attempt. `MainActivity` marks a
previous-boot log as preserved instead of deleting it. `BootReceiver` starts
its own fresh rotated log before reporting the autorun banner; do not unify its
thread/wake-lock path with the UI service.

### The exploit runs in the :jailbreak process

`JailbreakService` (manifest `android:process=":jailbreak"`) hosts the whole
run; the UI process never calls `ExploitRunner.run` directly. Rationale: the
run blocks (`p.waitFor`) for its whole duration and churns memory (asset
staging, the crash_dump spawn storm) — a stalled or dying run must never
freeze or take down the UI process. Communication is one reply `Messenger`
handed over in the start intent: `MSG_LOG` per report chunk (the UI-side
handler runs on the main looper, so no `runOnUiThread`), `MSG_DONE` with the
exit rc. The service mirrors `soft_reboot`/`last_run_success` into the
device-encrypted prefs and holds a partial wake lock (`dfroot:jailbreak`,
5 min cap) for the run. `BootReceiver` keeps its own boot path (thread +
`dfroot:boot` wake lock) — do not "unify" them.

### Success is dfm6; soft-reboot is a user preference

A successful run completes IN-LINE on grass (verified, 1.25): the poll loop
sees `dfm0`…`dfm5` progress markers and finishes at `dfm6`
("ksud start: SUCCESS") — ksud late-loads the manager's module, the
cleanup path restores the trampoline/shellcode/ko/crash_dump patches, and
the device stays up with `kernelsu` Live and `su` in `u:r:ksu:s0`. The
bootstrap only reboots (`ksud soft-reboot`) when the user preference
`soft_reboot` is enabled. Historical note: builds 1.19–1.23 appeared to
always reboot because decay-era bugs killed init; treat an unexplained
reboot ~1 s after `Triggering hook...` as a FAILURE, not success.
Diagnostics: a real panic boots with `ro.boot.bootreason=kpanic` and
leaves ramoops files in `/sys/fs/pstore` (the reservation exists:
`ramoops@0x46300000` in the device tree); a clean reboot leaves pstore
empty and plain `reboot` reasons.

### Thumb B.W T4: PC = insn + 4 (jmpback lesson)

Both Thumb branch encodings are scatter encodings where the byte distance is
measured from **PC = insn + 4**. The forward hook branch adds `from + 4`;
the jmpback (blob tail → `hook_off + 4`) sits at `shell_off + len - 4`, so
its distance must be `(hook_off + 4) - (shell_off + len)` — without the
`+4` the branch resumes at `hook_off + 8`, two instructions past the
replayed window, and init dies exactly when the blob returns (found live
on grass after 8 runs; the arm64 formula happens to work because A64's
imm26 is pre-shifted). Mask the 25-bit field (`& 0x01FFFFFF`) BEFORE
extracting S/I1/I2 — sign-extended negatives poison the fields.

### Bridging through crash_dump (splicehelper)

- The helper is spliced into the crash_dump page cache and speaks only
  raw syscalls. Both read and write modes move exactly 16 bytes via
  `splice` on **fd 1** — the parent `dup2`s its pipe write end there
  before exec. **Never use fd 0**: on every SELinux domain transition
  the kernel's `flush_unauthorized_files` (security/selinux/hooks.c,
  verified against v5.15) replaces inherited fds the new domain
  (`crash_dump`) lacks open-file perms on — including stdio 0/1/2 —
  with /dev/null, and whether fd 0 survives varies per boot (run 6
  failed with helper exit 3 this way; fd 1 never failed).
- Helper argv: `<offset decimal> <path> ["r"]` — "r" splices 16 bytes
  of file content OUT to fd 1 (no SPLICE_F_MOVE), absent splices the
  file page IN from fd 1 (write mode adds SPLICE_F_MOVE). Exit codes:
  0 = 16 bytes moved, 1 = open failed or short move.

## CI build quirks (learned the hard way — do not regress)

- **Workflow parse**: a literal `${{ }}` inside a `run: |` block is evaluated by
  GitHub even though it sits in a shell comment; an empty expression fails the
  whole workflow parse and push events silently never start a run. Never write
  an expression template in a comment inside a block scalar.
- **Keystore path**: gradle resolves the `KEYSTORE_FILE` env against the `app/`
  module dir. The workflow decodes the keystore to `<repo>/app/keystore.jks`,
  so it must export it as `${{ github.workspace }}/app/keystore.jks`
  (absolute), otherwise `validateSigningRelease` looks for `app/app/`.
- **clang .S default state**: the NDK assembles `.S` files in the state of
  `-mthumb`. A file that must start in ARM state needs an explicit `.arm`
  directive (`libcxx32.S`); GNU as defaults to ARM, which is why a binutils
  check alone is not proof.
- **clang mov immediates**: clang's integrated assembler cannot fold
  `symA - symB` inside a `mov` immediate (GNU as can). Spell the constant out
  as a `.equ` and guard each `.asciz` copy with an `.if`/`.error` length check
  (`SELINUX_CTX_LEN` in `libcxx32.S`).
- **32-bit largefile**: on armeabi-v7a `off_t` is 32 bits and `splice()` takes
  an `off64_t *`; carry file offsets through the jni code as `off64_t`
  (`_LARGEFILE64_SOURCE` is defined in `CMakeLists.txt` and guarded at the top
  of `elf_parser.c`).

## Verification before reporting done

1. The Build workflow compiles and runs `tests/ko_select_test.c` with
   `-I app/src/main/jniLibs` successfully.
2. The Build workflow is green on the pushed commit and produces the
   `WearDirtyFrag` artifact containing a signed `WearDirtyFrag.apk` (both ABIs
   when relevant).
