<!-- Copyright (C) 2026 The DirtyFrag Contributors; SPDX-License-Identifier: GPL-2.0-only -->

# 内核支持列表

WearDirtyFrag 将内核兼容性分成两个独立层次：项目是否提供对应 KMI 的模块，以及该内核构建是否已列入支持列表。KMI 可匹配不代表固件仍存在漏洞，也不保证提权成功。

## 支持列表

列表文件是 [`app/src/main/res/raw/supported_kernels.txt`](../app/src/main/res/raw/supported_kernels.txt)。每个非注释行保存一条完整的 `uname -a` 输出；本次首条记录来自小米手表 5：

```text
Linux localhost 5.15.137-android14-11-maybe-dirty #1 SMP PREEMPT Thu Jan 1 00:00:00 UTC 1970 armv8l Toybox
```

应用通过 `android.system.Os.uname()` 获取当前内核，不执行 `su`，不为检测启动提权流程。匹配时要求完整的内核 release 和 version 均一致，不使用 `5.15.*` 等宽泛前缀。主机名、用户空间架构和 `Toybox` 等命令实现后缀不是内核构建身份，不参与比较。

## 界面状态

在无需处理权限、管理器选择或已有提权状态时，首页显示：

| 条件 | 标题 | 副标题 | 能否长按尝试 |
| --- | --- | --- | --- |
| 精确内核构建在列表中，且 KMI 在项目支持表中 | 已支持 | 已支持当前内核，长按以提权 | 可以 |
| 内核构建不在列表中，但 KMI 在项目支持表中 | 内核未支持 | 未支持当前内核，长按仍可尝试 | 可以 |
| KMI 不在项目支持表中，或无法识别 KMI | 内核完全不支持 | 不支持此内核提权 | 不可以 |

KMI 来自内核 release 中的 `androidNN` 标记及内核主、次版本，不能使用 Android 系统版本替代。例如，本次记录的 KMI 是 `android14-5.15`。

当前支持的八个组合为 `android12-5.10`、`android13-5.10`、`android13-5.15`、`android14-5.15`、`android14-6.1`、`android15-6.6`、`android16-6.12`、`android17-6.18`。界面的精确 KMI 检查不修改 Native 模块选择器及其历史回退行为；本次也不改变开机接收器流程。

## 维护与验证

- 新增支持记录时，保存设备的完整 `uname -a`，并核对 release/version 和 KMI；不能仅凭 KMI 命中宣称新固件已支持。
- 模块支持范围变化时，同步更新 `KernelSupport.java` 中的 KMI 集合和 CI 矩阵，保持与已提交模块一致。
- GitHub Actions 编译并运行 `tests/KernelSupportTest.java`，覆盖精确命中、不同补丁/构建、未列入记录但 KMI 兼容、缺失或错误 KMI，以及全部八个已提供模块。所有编译均在 CI 完成。
