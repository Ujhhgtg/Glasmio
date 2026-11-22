# 上游合并验证

本次将 `NEORUAA/Glasmio` 的 `main`（`64b2d00746480c2136a77840cdb849c5505f8b6c`，包含 0.1.4）合并到本地 `cc4885a`。上游提供新的菜单拖动选择、子菜单过渡、安全区、导航及渲染优化；本地已完成的交互修复继续保留。

## 冲突处理

- 菜单保留上游的拖动选择与 panel transform，同时保留本地在绘制阶段切换来源、等待 Popup 首帧和退出归还来源的流程。
- Sheet 使用上游新的窗口布局与物理坐标，并根据本帧实际子高度定位，保留内容高度动画与连续材质过渡。
- PageBody 同时支持上游按需启用 capture 与本地经过审计的内容录制复用。
- 搜索按钮采用上游布局阶段测量。合并时保留的 compact 进度限制已按用户后续确认撤销，恢复平滑越界回弹。
- Sample 采用上游壁纸来源复用及 Android 12 兼容判断，保留删除 Reduce Transparency 设置、HDR 状态栏策略与搜索底栏首帧修复。

## 验证结果

- Debug、Release、两个 instrumentation APK 及 Release vital lint 构建通过。
- 四模块 JVM：180 项通过，3 项原有跳过，零失败。
- AVD 为 `emulator-5580`、API 37；21 项 sample 交互回归全部通过，覆盖 Sheet、Adaptive、文本选择、消息菜单、Compact、HDR 状态栏、搜索、导航中断及 backdrop 复用。
- UI/rendering 选定 21 项中 19 项通过：包含本地全部 17 项 UI 回归与上游 mip 活源、菜单 field snapshot 两项测试。

以下两项上游新增测试未通过：

| 测试 | 失败 |
| --- | --- |
| `nativeMenuOpticalOutputSupportMatchesTheFullFilteredPlane` | `scale=1`、关闭、浅色、透明、非 Gaussian 的菜单光学输出像素对照失败。 |
| `popupRefreshesOnPresentingWindowDrawsOnlyWhenSettled` | 背景刷新等待 5 秒后超时。 |

将同一上游提交独立导出、构建并在同一 AVD 执行，两项均在相同断言失败。没有将它们归因为合并回归，也没有放宽断言或绕过测试。经用户确认，本次照常合并并记录，修复留待后续处理。

构建日志、合并版本与纯上游版本的原始测试结果保留在 [本地验证目录](../.local-research/upstream-merge-20261122/)。这些 AVD 结果不构成真机帧率或 HDR 发光验收。
