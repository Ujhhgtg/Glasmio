# Sample 交互与渲染后续修复

本轮继续以 `sample` 的实际操作为入口。按压反馈参考用户提供的八张 iPad 截图，交互与渲染所有权参考 [Miuix](https://github.com/compose-miuix-ui/miuix)。截图、Release 崩溃原文、匹配 DEX、探针与 AVD 证据保留在 [本地研究目录](../.local-research/followup-20261115/)，不随 Git 提交。

## 已实现的交互变化

| 问题 | 实现与验证边界 |
| --- | --- |
| 1. Alert 按钮 | 主操作复用标准 `GlasmioButton` 的 prominent 玻璃变体，并采样 Alert 自身的材质背板。同一次真实按压同时触发按钮 lift 与父 Alert 形变。Cancel 与 destructive 操作保留普通填充，浅色按下变浅、深色按下变深，按下和松开均有 150 ms 过渡。普通列表 indication 在按下、松开时均立即切换。 |
| 2. Sheet 全屏材质 | 底板、内容 vibrancy、分组背景与文字使用同一个连续玻璃进度，去除内容配色的二值阈值，避免不透明内容瞬间遮住正在过渡的底板。 |
| 3. Sheet 内容高度 | `fitContent` 使用临界阻尼的实时高度动画；定位阶段读取本帧实际子高度，底边不依赖晚一帧的测量状态。原有拖动、控制器呈现与 IME 偏移继续叠加。 |
| 4. Alert 退出阻塞 | 保留原生 404 ms 曲线，在每帧 opacity 达到不可见量化尾部时释放 Dialog，而不等待动画的数学终点。原生绘制与批量推进两组日志均发现约两帧启动开销；边界采用严格小于 `1.5/255`，对应舍入后至多一个 8-bit 级别。真实 WindowManager 触摸验证关闭后 368 ms 可点击底页，并覆盖退出中重开。 |
| 5. 连续 Tab 按压 | 两次真实按压都保留 lift；最短 220 ms 的 lifted lifetime 会使第二次附加形变量较小。未增加并发保护或夸张第二次形变。测试先确认页 2 已呈现，再于该 lifetime 内按回页 1。 |
| 6. Reduce Transparency | 删除 sample 设置、持久化值与 HDR 联动；旧偏好值保存时清除。库的既有兼容 API 不作为 sample 的用户选项。 |
| 8. HDR 后黑色状态栏 | 宿主明确关闭 status-bar contrast scrim。AVD 覆盖继承 contrast=true 的启动、HDR 设置与主题往返、强制 HDR/SDR 属性、重建及恢复，使用系统整屏截图验证透明背景。SDR AVD 不证明特定 OEM 的 HDR 显示行为。 |
| 9. 小标题初始化策略 | header scroll 初值使用未折叠状态。旧 `null` 对照在同一个 Compose 截图回归中也通过，因此这只是确定的初始化策略，不能证明用户报告的小标题闪帧已修复。原始问题仍列为待办，未完成的原生帧探针已归档撤回。 |
| 10. 菜单退出中的返回 | 消息菜单在准备、显示和退出期间保留 Back 所有权；窗口移除后交还页面。重复系统 Back 覆盖进入早期、进入中与退出中。 |
| 11. Compact 外形 | 布局、材质尺寸、内缩与相邻搜索控件使用同一有界进度，防止原始 spring 过冲把 48 dp 圆形压成约 43.9 × 47.8 dp。保留原弹簧的运动时间。 |
| 12. 消息菜单进入末端 | 保留弹簧阻尼与越界回弹，收紧进入进度的终止精度，减少最终归位的像素跳变；不延长退出窗口。 |
| 13. 快速返回崩溃 | 匹配安装 APK 的 DEX 精确定位到 reaction 退化 primitive 与 bridge PathOps。native 与 clip 共用转换后的有效几何，使用同向 NonZero 子路径形成并集，去除近零路径布尔合并；没有捕获异常或静默兜底。 |

## 性能研究

受控环境为 `emulator-5580`，API 37、1080 × 2400、host GPU；真机只读取用户授权的崩溃与安装 APK，未用于操作测试。这些 AVD 数据不能代替用户设备的帧率验收。

用户最新决定是保留 HDR 开关，本轮停止 HDR 性能优化，并将所有未完成的性能候选存档撤回。A、B、C、D 与 Shadow 实验均不进入本轮交付；状态栏 contrast bugfix 与已通过的 `HdrStatusBarPolicyTest` 继续保留。

| 已撤回的实验 | 研究与证据存档 |
| --- | --- |
| A：progressive Gaussian H/V 中间纹理屏障 | [barrier](../.local-research/followup-20261115/performance/barrier/)、[结论](../.local-research/followup-20261115/performance/progressive-barrier.md) |
| B：按列表项分区采样及其公共 API | [partitioned-source-archive](../.local-research/followup-20261115/performance/partitioned-source-archive/) |
| C：HDR 颜色 carrier 与实验 GPU tests | [hdr-transport](../.local-research/performance/hdr-transport/) |
| D：背景 source 持有的共享 mip 纹理及实验测试 | [shared-mip-archive](../.local-research/followup-20261115/performance/shared-mip-archive/) |
| Shadow：导航阴影四边 ROI、source exterior 与诊断 API | [source-owned-shadow](../.local-research/followup-20261115/performance/source-owned-shadow/)、[导航收尾记录](../.local-research/followup-20261115/navigation/closeout.md) |

这些候选没有同时完成视觉一致性与稳定性能收益的验收。分区方案还发现静态 display list 可能保留旧筛选集合；共享 mip 未通过完整像素对照；阴影 ROI 虽通过十六组像素对照，正式 Search 配对仍出现相同尺寸的大纹理上传。均未通过降低光学核、分辨率或色彩精度来绕过验收。

Search 的首进和热进均有尖峰；热进几乎没有 shader 编译，仍存在 RenderThread flush 与 UI `postAndWait` 等待，尚未得到通过回归的根因修复。本轮停止继续试验，已有 Skia/Perfetto 线索保留在 [Search 诊断记录](../.local-research/followup-20261115/navigation/search-skia-diagnostic.md)。

Perfetto 的 service-global `traced_chunks_discarded` INFO 与本次 buffer/writer 丢失分开记录。已检查的 trace 没有本 session 的 buffer overflow、writer 丢包或失败 flush；官方源码与原始 `trace_stats` 对照见 [计数解释](../.local-research/followup-20261115/performance/perfetto-source/FINDINGS.md)。SurfaceFrame latency、实际呈现间隔、scope 耗时及 scheduled CPU 分别报告，不对 latency 取倒数称为 FPS。

## 明确保留的待办

- 第 7 项 HDR 性能：按用户决定暂停，保留开关；未完成优化全部撤回，不能宣称帧率问题已解决。
- 第 9 项原始小标题闪帧：尚未受控复现；`scroll=0` 初始化策略及旧 Compose smoke test 不构成修复证明。
- 第 14、15 项性能问题：尚未完成根因修复与验收；Search 与导航的分析、失败对照和候选源码保留在本地存档，活动代码不留下实验 API 或诊断开关。

## 回归入口

- UI：`SheetTransitionTest`、`ColorPickerSheetHeightTest`、`ModalFeedbackTest`、`GlasmioIndicationTest`、`MessageBubbleRenderingTest`。
- Sample：`MenuLifecycleTest`、`NavigationFeedbackFrameTest`、`HdrStatusBarPolicyTest`、`SampleTitleFrameTest`、`SampleSearchTransitionTest`。
- JVM：`AlertMotionTest`、`MessageContextMotionTest`、`MessageReactionGeometryTest` 及既有四模块套件。

已通过的 Alert、Sheet、Color Picker、消息菜单与路径回归可逐项查阅 [验证索引](../.local-research/followup-20261115/modals/validation.md)。最终构建和选定回归结果在研究目录记录；未完成的性能实验、旧版本采样与未复现问题不计作最终验收。
