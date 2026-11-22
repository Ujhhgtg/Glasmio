# Sample 交互与滚动修复

本轮问题来源于 `sample` 的操作体验。行为参考 [Miuix](https://github.com/compose-miuix-ui/miuix)、Compose Foundation 和 Material 3；没有直接复制 Miuix 实现。

## 手势与状态

- Sheet 的 `draggable` 不再用 `isAnimationRunning` 开启 `startDragImmediately`。后者在 DOWN 阶段抢占事件，也跳过平台 touch slop；恢复默认行为后，settle 中的内容点击和阈值内轻微移动都能被子控件接收。
- Adaptive Slider 按实际 thumb 中心行程映射数值，保留手指相对 thumb 中心的按下偏移；同一公式支持 RTL。
- Adaptive Segmented Control 使用一个持续存在的选中 pill 和每项一个图标组合实例。展开改变几何和材质，不再用两份选中图标与胶囊交接。普通静止状态不挂载额外玻璃材质。
- Text Editing 把取消选区与关闭菜单作为同一状态变更；Foundation 或调用方折叠选区时也清除自定义菜单。

细节与行为证据见 [本地手势分析](../.local-research/interaction-regressions/gestures-controls.md)。

## 菜单

- Portal 的取得、来源隐藏和 lease 释放分开管理。Popup 的绘制路径就绪前保留来源；归还来源时保留 portal 管线，但停止绘制替身。
- 来源和替身在绘制阶段读取同一可见状态，避免 Popup composition 中的旧 Boolean 快照多绘制一帧。透明来源的重复叠加会从 50% 变成 75% 覆盖，因此回归使用半透明来源直接检查屏幕像素。
- Messages 不再固定保留退出窗口 900 ms。Tapback 根据退出弹簧首次归零和最后一个通道的延迟确定约 430 ms 的尾部；已归零的通道不再反弹，防止 reaction 尾部阴影重现。
- 动态轮廓切线使用至少一个场 texel 的探针，径向采样从 96 提高到 144。动画帧中三次曲线偏离零场的最大误差由约 0.505 px 降到 0.149 px；没有放宽原 0.35 px 回归阈值。

相关证据见 [菜单分析](../.local-research/menu-lifecycle/findings.md)、[菜单实现说明](dropdown-motion.md) 和 [消息实现说明](ios-message-bubbles.md)。

## 导航与反馈

- 搜索路由的第一帧即使共享进度仍为零，也保留原 Tab Bar；后续帧只更新同一实例的缩放与透明度。
- Compact 示例的 spring `visibilityThreshold` 与库的滚动驱动统一为 `0.0001f`。320→48 dp 的计算中，终止宽度误差由约 2.66 dp 降至 0.027 dp，保留既有弹簧过冲。
- Back 打断进入中的 Push 时，保留原 A→B 的物理轨道，从当前展示位置 seek 回零，再完成到 A。Header 使用相同轨道和时钟，并进入 `Canceling`；普通 Back 不继承旧手势速度。
- `GlasmioTheme` 提供 `GlasmioIndication`。普通列表、偏好行、卡片、实色 Alert 按钮、Scope 按钮、Pop-up Button、文本工具栏和 Sidebar 行使用整个控件的按压覆盖，不产生 ripple。玻璃控件继续使用已有光学反馈；外部点击关闭层继续禁用 indication。

导航数值探针见 [本地 spring 端点结果](../.local-research/navigation-20261115/spring-endpoints.txt)。

## 绘制成本与适用边界

`sample` 原有两层独立的整页录制：`pageBackdrop` 和 `GlasmioPageBody`。两层各自先直接绘制再录制，使实际内容在一次失效时绘制四次。现在经过审计的 sample 页面显式启用复用，只记录一次并重放同一 display list。AVD 回归比较实际滚动前后的玻璃像素，并断言叶节点绘制次数从四次变为一次。

调用方通过 `glassBackdropSource(backdrop, reuseContent = true)` 或 `GlasmioPageBody(reuseBackdropContent = true)` 显式启用。只适用于可见绘制和 capture 绘制一致的内容；依赖 `drawContext.graphicsLayer` 身份或自行修改公开 capture layer 的自定义内容继续使用默认独立路径。底层节点仍验证 callback、layer owner 和图层属性，保留不满足条件时的回退。

底栏原先还依次采样同一个完整页面和它的半分辨率副本。`rememberSharedGlassBackdrop(base, source, opaqueSource = true)` 仅在 `base === source` 且调用方确认采样区域不透明时省去前一次完整页面引用。Sample 的导航宿主始终绘制不透明背景，并使用这个 opt-in。原双参接口和显式 `opaqueSource = false` 保留透明源的双层合成语义；没有改变现有采样分辨率、光学内核或颜色处理。

GPU 管线仍是 Skia/OpenGL。剩余成本主要在包含多个玻璃子树的页面被 header、progressive blur 等消费者引用时的 RenderThread/HWUI 工作；减少 Kotlin 绘制次数不等于整帧耗时下降四倍。

## AVD 测量

环境为 `via-api37-16k`、Android API 37、1080×2400、60 Hz、host GPU。固定每个页面两组预热及四组相同的上下滑动，通过 Perfetto 的实际应用窗口 FrameTimeline、UI/RenderThread scope 和 scheduled CPU 分别分析。构建、截图和 instrumentation 不与性能采样同时运行。

同一组前后采样的结果如下，仅用于说明该 AVD 中的成本变化：

| 页面及指标 | 原版 | 优化版 |
| --- | ---: | ---: |
| Home UI scope P95 | 4.50 ms | 4.64 ms |
| Home RenderThread scheduled CPU／SurfaceFrame | 2.66 ms | 2.43 ms |
| Home SurfaceFrame latency P95 | 16.65 ms | 16.65 ms |
| Materials UI scope P95 | 14.19 ms | 11.31 ms |
| Materials RenderThread scheduled CPU／SurfaceFrame | 12.22 ms | 11.96 ms |
| Materials SurfaceFrame latency P95 | 33.32 ms | 33.32 ms |

这些是最终 APK 的一次受控前后配对，包含宿主和模拟器调度差异，不能当作 Snapdragon 120 Hz 的验收结果。SurfaceFrame latency 包括管线排队，不能取倒数当作动画 FPS。早期配对中较大的 Home 尾帧改善没有在最终配对重现，因此没有引用为最终收益。Materials 的帧延迟未显著改善，第 8 项仍未完全解决；本轮只确认去除了重复工作并降低部分 CPU 成本，不支持“已达到 120 FPS”的结论。

原始 APK、探针源码、采样区间、包/PID 身份和逐帧分析保留在 [本地设备证据](../.local-research/interaction-20261115/)。最终配对为 `baseline-final/` 与 `final/`。最早的 `baseline/` trace 存在 buffer 丢失，已排除；`baseline-v2/`、`candidate-v2/` 和 `candidate-v3/` 仅保留为中间调查记录。

## 回归入口

- JVM：`glasmio-core`、`glasmio-glass`、`glasmio-ui`、`glasmio-scaffold` 的 `testDebugUnitTest`。
- AVD：`GestureRegressionTest`、`MenuLifecycleTest`、`SampleSearchTransitionTest`、`NavigationClockTest`、`PageBackdropRecordingTest`。
- 渲染：`GlasmioIndicationTest` 与 `NavigationRenderingTest` 中的 capture replay、Adaptive、菜单材质与阴影回归。

构建与最终设备测试日志位于 [本地验证目录](../.local-research/interaction-20261115/)。

最终构建通过 Debug、Release 及 Release vital lint；四个模块共 151 项 JVM 测试通过，另有 3 项原有跳过。本轮选定的 31 项 AVD 交互与渲染测试全部通过。
