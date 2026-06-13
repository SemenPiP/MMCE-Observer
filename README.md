# MMCE Observer

MMCE Observer 是一个面向 Minecraft Forge 1.12.2 与 Modular Machinery Community Edition 的观察辅助模组。

模组新增 `mmceobserver:observer_goggles` 观察眼镜，可装备在头盔栏。装备后可以在世界内显示附近 MMCE 功能仓标签、输入/输出描边，以及已成型 MMCE 控制器的运行状态面板，方便调试大型多方块机器。

## 功能

- 显示 MMCE / ModularMagic / 附属功能仓的世界内标签。
- 输入仓绿色描边，输出仓红色描边，中性功能仓紫色描边。
- 标签始终朝向玩家视角，支持显示等级、隐藏等级、隐藏文字三种模式。
- 潜行右键手持观察眼镜打开设置界面，集中调整观察范围、文字模式、控制器面板开关、控制器面板范围和最多显示面板数量。
- 控制器面板只显示已成型机器，内容包含机器中文名称、线程状态、合成进度条和延时信息。
- 控制器面板按玩家视角显示，位置位于控制器上方并向玩家方向前移。
- 装备眼镜时隐藏 The One Probe 掉落物物品栏，避免与世界内渲染冲突。

## 构建

使用 JDK 11 运行 Gradle：

```powershell
.\gradlew.bat build
```

构建产物位于 `build/libs/`。
