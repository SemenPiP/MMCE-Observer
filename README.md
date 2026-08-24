# MMCE 可观方块（MMCE Observer）

> Minecraft 1.12.2 Forge 模组

为 **Modular Machinery CE** 提供**观察 / 预览**工具。佩戴**观察护目镜**（Observer Goggles）后可以查看多块机器的内部组件、控制器面板、运行状态等，并结合配置与网络同步进行展示（服主/玩家调试用）。

- `ItemObserverGoggles`：观察护目镜（可配置）；
- `MMCEControllerIntrospector`：控制器内部探视（读取组件/配方状态）；
- 面板与网络同步（`ControllerPanelData/Request`、`GogglesSettings`、`CycleRange`、`ToggleControllerPanel` 等消息）；
- 客户端界面与样式配置（`GuiObserverGogglesSettings`、`ObserverStyleConfig`）。

## 信息

- **modid**：`mmceobserver`
- **mod 名**：MMCE Observer
- **版本**：`1.0.22`（本地最新；远程已发布 `1.0.21`）

## 构建

```bash
./gradlew build
```

> 说明：`build/`、`run/`、`.gradle/` 等构建产物已由 `.gitignore` 排除；`libs/` 第三方依赖不入库。
