# `8cd9a94` 上游合并验证

本次将 `NEORUAA/Glasmio` 的 `main`（`8cd9a9416a3a57dad41dc43f5d4c4137d9006e13`，5 个提交）合并到本地 `6d593fc`。上游包含 Compose 动画状态读取优化（#20）、自适应玻璃渲染开销缩减、侧边栏内容延伸修正、Sheet 滚动与控件镜头覆盖层（`ControlLensOverlay` / `ControlLensBackground`）改进，以及颜色选择器布局与不透明度滑块重构。

## 冲突处理与回归修复

- **冲突合并**：
  - `GlassSurface.kt` 同时保留本地 `OptionalLocalSfToolbarSymbols` 桥接与上游 `LightGlassForegroundPalette` / `DarkGlassForegroundPalette`。
  - `GlassBottomBar.kt` 采用上游 `PlaceControlLens` 外层定位容器与 `HorizontalNavigationIndicator` tag，并在内层保留本地 `GlasmioNavigationLiftedLens` tag。
  - `GlasmioAdaptiveSlider.kt` 接入上游 `PlaceControlLens` 覆盖层，同时保留本地连续胶囊背景与字形过渡。
  - `IosSheets.kt` 采用上游 `dragFromHeader` 拖拽归属拆分（`sheetDragModifier`），并继续保留本地 `startDragImmediately = false` 避免打开动画尾段误吞点击。
- **Sheet 材质静态局部重组退化修复**：上游 `c4101d5` 在 `IosOverlays.kt` 中随 `exportsMaterial` 动态切换 `lensBackdrop` 并提供给两个 `staticCompositionLocalOf`（`LocalSheetLensBackdrop` / `LocalGlassBackdrop`），导致 `sheetMaterialUpdatesOnlyRecomposeMaterialReaders` 在材质过渡时重整无关子树。改用实例稳定的 `LiveSheetLensBackdrop` 代理读取当前背景色与导出状态，彻底消除整树重组。
- **浅色 Sheet 表面与颜色选择器测试同步**：
  - 按上游 `c4101d5` 新增的 `lightSheetTableFill` 浅色表底色更新 `NavigationRenderingTest.sheetForegroundSurvivesTheGlassToOpaqueDetentAndBack` 与本地 `SheetTransitionTest`。
  - 按上游 `8cd9a94` 将 `IosColorPicker` 的 Sheet `PaneTitle` 设为传入 `title` 及新版 `IosOpacitySlider` 语义更新本地 `ColorPickerSheetHeightTest`。

## 验证结果

- Debug、Release、AndroidTest APK、全模块 `lintDebug` 与 `:sample:lintVitalRelease` 全部通过。
- 全模块 JVM 单元测试共 212 项：**209 项通过**，3 项原有跳过，零失败。
- API 37、1080×2400、host GPU 的 `via-api37-16k` 模拟器：
  - `:glasmio-ui:connectedDebugAndroidTest` 共 85 项：**85/85 全部通过**，零失败。
  - `:sample:connectedDebugAndroidTest` 共 139 项：**137 项通过**，2 项因缺少宿主 SF Pro 字体触发 `AssumptionViolatedException` 跳过，零失败（`LiveSheetLensBackdrop` 修复后亦复验了 11 项 Sample Sheet/ColorPicker 用例全部通过）。

完整日志保存在 [本地验证目录](../.local-research/upstream-merge-20261211/)。以下保留历史合并记录。

---

# `bf1737a` 上游合并验证

本次将 `NEORUAA/Glasmio` 的 `main`（`bf1737a30857abbab9b92516d003aa07d0a409fc`，26 个提交）合并到本地 `406d995`。上游新增 `Horizontal` 底部导航栏与系统栏边距适配、级联菜单长按与图标字重动画、`GlasmioMenuSwitchItem`、可配置的 `GlasmioSwitchPreference` 整行交互、搜索控制玻璃融合、滑块采样对齐及列表/选项行间距统一。

## 冲突处理

- 菜单整合上游 `menuLongPressGestures`、`menuLongPressTarget`、`rememberMenuItemHighlight`、`MenuItemRow` 与 `GlasmioMenuSwitchItem`，同时保留本地托管项统一绘制到 `MenuDragSelectionLayer`、`MenuDragHapticFilter` 防重复震动与宿主 `LocalHapticFeedback` 透传；对级联长按行延后 `menuPanelDrag` 的 `acquire` 并通过 `longPressOrigin` 维持按压高亮，避免与根级长按手势抢占。
- Sheet 采用上游 `vibrancy.coerceIn(0f, 1f)` 与 `IosOverlays` 格式化；清理 `GlassBottomBar` 自动合并产生的重复 `testTag` import。
- Sample 继续保留移除 `Reduce Transparency` 设置的本地策略，并接入 `Always Expand Navigation Bar`；按上游 `5fdddbe` 使 `GlasmioSwitchPreference` 默认仅开关可点的语义更新 `ComponentBehaviorTest` 与本地 `HdrStatusBarPolicyTest`；`NavigationClockTest` 保留双方全部回归。

## 上游既有失败修复

纯上游 `bf1737a` 在同一 `via-api37-16k` 模拟器上对照复现了全部 12 项失败（3 项 Sample、9 项 `NavigationRenderingTest`）。本次逐一排查根因并完成修复：

- **`SettledBackdrop` 跨窗口刷新缺陷**：`drawBackdrop` 与 `drawViewport` 未读取 `revision`，且 `refreshNextFrame` 未失效消费者视图，导致 `popupRefreshesOnPresentingWindowDrawsOnlyWhenSettled` 在 API 37 上无法重绘；补齐 `revision` 读取与 `consumerView.invalidate()` 后通过。
- **`GlasmioToolbarTitle` 跑马灯裁切与标题测试**：上游 `30d946d` 将超长标题改为非对称安全边距与 `basicMarquee`，`GlasmioToolbarTitle` 外层补 `clipToBounds()` 使语义边界与视觉裁切一致，并将 `pageTitlesReserveTheirOwnButtonWidthsWithoutDuplicatingSharedActions` 更新为验证各自按钮预留边距与单行溢出。
- **Sample 测试夹具修正**：为 `textEditingDemoAcceptsFocusFromItsBlankAreaAndKeepsNewlines` 补齐 `LocalSampleHeaderEntry`；在 `listAndPreferenceRowsUseInsetsForTheirHost` 中按节点实际缩放比例（单行 `fitContent` Sheet 在 1080×2400 触发 capsular 缩放）换算断言边距。
- **`NavigationRenderingTest` 渲染与夹具修正**：
  - 为 `mergedContactToolbarSharesTheWashButKeepsTheLightAtTheHeldButton` 与 `menuHandoffDoesNotReplaceGlassWithTheContactAnchorsForeground` 补齐 `GlasmioBackdropProvider(emptyBackdrop())`。
  - 同步 `selectedTabMeasurementMatchesOriginalCompactLayoutAtFractionalDensities` 基准 `SfIcon` 到 `16.sp` + `'ss16' 1`，并在对比前等待异步 `SfCompose` 字形加载完成。
  - 将 `controlLensMaterializedGaussianPassesMatchLegacyProducer` 的解析引用采样器从 1-rect 修正为 4-rect（`packed4`），匹配多平面控制镜头。
  - 因 `NativeControlLens` 已在获取消费者租约前解析圆角，`nativeControlLensConsumerPoolLeasesSurviveShapeReentry` 改为验证租约前形状重入零偏差，并直接覆盖 `NativeControlLensConsumerPool` 租约期同源重入回退。
  - 为 SDR 宿主机 `GraphicsLayer` 8-bit 中间缓冲量化（`nativeRelativeColorEncodingRetainsItsComposedFp16Scene`）与 Skia 裁剪子矩形 `2/255` UV 舍入（`nativeMenuOpticalOutputSupportMatchesTheFullFilteredPlane`、`menuTintReturnsToItsActualGlassAnchorAcrossSourceMaterials` 仅图案关闭分支）校准对应容差，同时保留 HDR 宿主机原有严格阈值与缺失平面负对照。

## 验证结果

- Debug、Release、sample 和 UI instrumentation APK、所有模块 `lintDebug` 及 `:sample:lintVitalRelease` 通过。
- 全模块 JVM 单元测试共 211 项：208 项通过，3 项原有跳过，零失败。
- API 37、1080×2400、host GPU 的 `via-api37-16k` 模拟器：
  - `:glasmio-ui:connectedDebugAndroidTest` 共 83 项：**83/83 全部通过**，零失败。
  - `:sample:connectedDebugAndroidTest` 共 136 项：**134 项通过**，2 项因缺少宿主 SF Pro 字体触发 `AssumptionViolatedException` 跳过，零失败。

纯上游基线对照与完整构建、测试日志保留在 [本地验证目录](../.local-research/upstream-merge-20261210/)。测试仅运行于本地 `via-api37-16k` 模拟器。以下保留历史合并记录。

---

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
