 /**
  Copyright © 2018 Odzhan. All Rights Reserved.

  Redistribution and use in source and binary forms, with or without
  modification, are permitted provided that the following conditions are
  met:

  1. Redistributions of source code must retain the above copyright
  notice, this list of conditions and the following disclaimer.

  2. Redistributions in binary form must reproduce the above copyright
  notice, this list of conditions and the following disclaimer in the
  documentation and/or other materials provided with the distribution.

  3. The name of the author may not be used to endorse or promote products
  derived from this software without specific prior written permission.

  THIS SOFTWARE IS PROVIDED BY AUTHORS "AS IS" AND ANY EXPRESS OR
  IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
  WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
  DISCLAIMED. IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR ANY DIRECT,
  INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
  (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
  SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION)
  HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT,
  STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN
  ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
  POSSIBILITY OF SUCH DAMAGE. */

  // symbolic constants for Linux/ARM (EABI)

  .equ BUFSIZ,               64
  .equ NULL,                 0
  .equ SIGCHLD,              17

  // sched.h — the clone flag subset the shellcode actually uses
  .equ CLONE_CHILD_CLEARTID, 0x00200000
  .equ CLONE_CHILD_SETTID,   0x01000000

  // fcntl.h
  .equ O_ACCMODE, 00000003
  .equ O_RDONLY,  00000000
  .equ O_WRONLY,  00000001
  .equ O_CREAT,   00000100
  .equ O_EXCL,    00000200
  .equ O_CLOEXEC, 02000000

  // Linux/ARM (EABI) system calls — ARM32 keeps its own legacy numbers,
  // not the asm-generic table the AArch64 side uses
  .equ SYS_exit,            1
  .equ SYS_close,           6
  .equ SYS_write,           4
  .equ SYS_unlink,         10
  .equ SYS_getuid,         24
  .equ SYS_execve,         11
  .equ SYS_clone,         120
  .equ SYS_gettid,        224
  .equ SYS_openat,        322

  // load any 32-bit immediate (ARMv6T2+: movw/movt, no literal pool needed)
  .macro movw32 Rd, imm
      movw    \Rd, (\imm) & 0xFFFF
      movt    \Rd, ((\imm) >> 16) & 0xFFFF
  .endm
