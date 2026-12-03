# 0.1.6 上游合并验证

本次将 `NEORUAA/Glasmio` 的 `main`（`611819ef9d62a65ebe7cff01275d234a450bf958`，0.1.6）合并到本地 `b6578b0`。上游新增玻璃扩散参数、SFCompose 图标、Tab 页面栈保留、滚动条、窗口级 Sheet overlay，以及导航、菜单与渲染改进。

## 冲突处理

- 按用户确认，sample 继续移除 Reduce Transparency 设置及 HDR 联动；保存设置时清除旧键。接入上游 Liquid Glass 参数页和扩散值持久化，保留 HDR 状态栏透明策略。
- 菜单采用上游新的窗口同步预览与来源归还流程，保留本地来源可见性 API 兼容入口和半透明来源逐帧像素回归。关闭交接完成后允许同帧释放 lease。
- 导航采用上游新的时钟、关闭场景保留与返回流程；本地按钮、系统 Back 和预测返回打断 Push 的回归继续通过。根页面标题按上游无 leading action 时靠左的布局验证相对位置。
- 保留 Sheet 连续材质与内容高度动画、普通控件按压反馈、144 点轮廓与场 texel 切线探针、Adaptive thumb 实际行程及抓取偏移，并接入上游横向手势所有权处理。
- PageBody 保留显式录制复用接口，同时支持上游 capture 高度与滚动条；共享 backdrop 保留透明来源默认双层合成及不透明来源 opt-in。搜索底栏持续挂载并跟随 morph 更新透明度。
- 页面栈保留后，测试通过页面列表 tag 限定作用域，避免误选后台保留页面；离散滑块点击边界根据 thumb 中心实际行程计算。

## 验证结果

- Debug、Release、sample 和 UI instrumentation APK、所有模块 `lintDebug` 及 sample Release vital lint 通过。
- 四模块 JVM 共 199 项：196 项通过，3 项原有跳过，零失败。
- API 37、1080×2400、host GPU 的 `via-api37-16k` 模拟器：45 项 Sample 回归通过，覆盖手势、菜单、导航、搜索、backdrop 录制、HDR 状态栏、设置、Tab 栈、SFCompose 和 Compact 回弹。
- 19 项 UI 回归中 18 项通过，包括本地 Sheet、Color Picker、Alert、按压反馈、消息几何以及上游 tab lens 轮廓回归。

`NavigationRenderingTest.menuTintReturnsToItsActualGlassAnchorAcrossSourceMaterials` 的 Patterned backdrop closing 对照失败：最大通道差 `0.007843137`（2/255），均值 `0.0020217934454029255`；最大误差阈值为严格小于 `1.5/255`。将同一上游提交独立导出、构建并在同一模拟器运行，得到完全相同的错误、数值和断言位置，未放宽测试阈值。此问题不是本次合并引入；经用户确认，接受记录该上游已复现失败并完成本次合并，修复留待后续处理。

原始构建、测试、纯上游对照和冲突记录保留在 [本地验证目录](../.local-research/upstream-merge-20261203/)。测试只操作本地模拟器，未操作连接的真机。这些结果不构成真机帧率或 HDR 效果验收。以下保留历史 0.1.4 合并记录。

---

# 0.1.4 上游合并验证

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
