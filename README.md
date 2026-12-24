# 深渊国度高版本兼容附属

面向 Minecraft 1.20.1 Forge 的非官方适配工程。当前为开发阶段，主线玩法和维度尚未迁完。

- 开发环境为 Java 17、Forge 47.4.23，工程位于 [1.20.1-forge-abyssalcraft-modern-compat](1.20.1-forge-abyssalcraft-modern-compat)。
- 本地资源来自玩家单独下载的 [AbyssalCraft 1.12.2 正式版 1.11.3](https://www.curseforge.com/minecraft/mc-mods/abyssalcraft/files/7253998)。预定安装位置为双端的 `mods/AbyssalCraft-1.12.2-1.11.3.jar`。兼容层只读取校验通过的原包。
- 工程不包含原作贴图、模型、音频或原包。修改说明与许可见工程内 `NOTICE.txt`、`COPYING.LESSER`、`COPYING`。发布时需另行提供对应源码。
- 在版本目录执行 `.\gradlew.bat compileJava bootstrapClasses processResources` 检查编译与资源。完整迁移后再做双端验收。

## 许可与来源

此项目为非官方开发版。HP 于 2026-12-24 基于 Shinoow 及贡献者的 [AbyssalCraft 1.11.3](https://github.com/Shinoow/AbyssalCraft/tree/3546c56249f8e0b93b992e593f0c4205868b2816) 修改，适配 Forge 1.20.1，涉及资源加载、方块与物品、机器、书本、传送、流体、异维度地形和部分生物。阶段性修改记录见 [NOTICE.txt](1.20.1-forge-abyssalcraft-modern-compat/NOTICE.txt)。

原作代码版权归 Shinoow 与贡献者所有（2012–2025）。本项目代码按 [GNU LGPL 第 3 版](LICENSE)（LGPL-3.0-only）发布，相关条款见 [GNU GPL 第 3 版](1.20.1-forge-abyssalcraft-modern-compat/COPYING)。原作的贴图、模型和声音由作者[保留所有权利](https://github.com/Shinoow/AbyssalCraft/blob/3546c56249f8e0b93b992e593f0c4205868b2816/LICENSE_ASSETS.md)，需要单独下载官方原包。Gradle Wrapper 沿用其自身许可。
