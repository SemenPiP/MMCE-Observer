# MMCE 可观方块（MMCE Observer）

> Minecraft 1.12.2 Forge · 模块化机械 CE 的观察 / 预览工具

佩戴**观察护目镜**（Observer Goggles）后，可以查看模块化机械 CE 多块结构的**内部组件、控制器面板、配方状态、分层/级**等信息，适合服主 / 玩家调试与预览机器。

## 功能特性

- **观察护目镜**：`ItemObserverGoggles`（可配置佩戴后的观察行为）。
- **控制器探视**：`MMCEControllerIntrospector`——读取机器控制器的组件 / 配方 / 状态数据。
- **客户端界面与样式**：
  - `GuiObserverGogglesSettings`：护目镜设置界面。
  - `ObserverStyleConfig`、`StyleEntry`：观察样式（颜色/描边等）配置。
- **网络同步与面板**：
  - `ControllerPanelDataMessage` / `ControllerPanelRequestMessage`：控制器面板数据请求与同步。
  - `GogglesSettingsMessage`、`ToggleControllerPanelMessage`、`ToggleTierMessage`、`CycleRangeMessage`：设置、面板开关、层/级切换、范围循环。
  - `NetworkHandler` 统一收发。

## 依赖

- Modular Machinery CE（MMCE）。

## 使用方法

1. 装备**观察护目镜**；
2. 看向模块化机械的多块结构，观看其组件 / 控制器面板 / 配方状态；
3. 在 GUI 中调节样式、显示层 / 级，便于调试与展示。

## 构建

```bash
./gradlew build
```

## 版本

- `1.0.22`（本地最新；远程已发布 `1.0.21`）

## 说明

- 仅上传源码与构建配置；`build/`、`run/`、`.gradle/`、`libs/` 不入库。
