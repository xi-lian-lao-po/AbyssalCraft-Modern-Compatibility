# 深渊国度高版本兼容附属

面向 Minecraft 1.20.1 Forge 的非官方适配工程。当前为开发验收版，包含四个异域维度、遗迹、首领、研究、仪式、法术和机器。

- 开发环境为 Java 17、Forge 47.4.23，源码位于 [src](src)。
- 本地资源来自玩家单独下载的 [AbyssalCraft 1.12.2 正式版 1.11.3](https://www.curseforge.com/minecraft/mc-mods/abyssalcraft/files/7253998)。安装位置为双端的 `mods/AbyssalCraft-1.12.2-1.11.3.jar`。兼容层只读取校验通过的原包。
- 工程不包含原作贴图、模型、音频、建筑模板或原包。结构读取器从本地原包读取结构 NBT，并从原包内的类文件静态提取固定放置数据、可拼接的部件以及模型几何。模板只在内存中转换和缓存，不加载或执行原作类。修改说明与许可见工程内 `NOTICE.txt`、`COPYING.LESSER`、`COPYING`。发布时需另行提供对应源码。
- 在仓库根目录执行 `.\gradlew.bat compileJava bootstrapClasses processResources` 检查编译与资源。生产环境使用 `compatJar` 生成的外层文件，内部的 game.jar 无法单独完成原包发现与隔离。

## 整合包与附属

- 兼容层的模组 ID 为 `abyssalcraft_modern_compat`。游戏内容沿用 `abyssalcraft` 命名空间。双端需使用同一版本的原包、兼容层及玩法配置，JEI 可选。请新建测试世界，旧版数字维度和物品数据值不能直接导入。
- `disableDreadlandsSpread` 可关闭高级恐惧瘟疫对群系的永久改变。1.20.1 的群系以 4×4 格为水平单位。扎哈尔的 `jzaharBreaksFourthWall` 会影响攻击它的创造玩家，包括切换模式、致命反击及再次攻击时移除头盔。
- 附属通过 Forge IMC 向兼容层发送注册信息。实体传注册 ID 或实体类型，物品传 ItemStack，机器配方传 CompoundTag。原矿物词典接口优先使用完整物品标签 ID，例如 `forge:ingots/iron`。标签重载会重新解析结果。
- 支持修格斯食物、瘟疫免疫和携带者、水晶、晶化、转化、物质化、尸鬼护甲贴图等 18 个原有消息名。多阶段插件发送 `registerPlugin` 和 `CompatPlugin` 实例。请按 1.20.1 重新编译附属，旧版 Forge 插件不参与类加载。

## 许可与来源

此项目为非官方开发版。HP 于 2026-12-24 基于 Shinoow 及贡献者的 [AbyssalCraft 1.11.3](https://github.com/Shinoow/AbyssalCraft/tree/3546c56249f8e0b93b992e593f0c4205868b2816) 修改，适配 Forge 1.20.1，涉及资源加载、方块与物品、机器、书本、传送、流体、异维度地形和生物。阶段性修改记录见 [NOTICE.txt](NOTICE.txt)。

原作代码版权归 Shinoow 与贡献者所有（2012–2025）。本项目代码按 [GNU LGPL 第 3 版](LICENSE)（LGPL-3.0-only）发布，相关条款见 [GNU GPL 第 3 版](COPYING)。原作的贴图、模型和声音由作者[保留所有权利](https://github.com/Shinoow/AbyssalCraft/blob/3546c56249f8e0b93b992e593f0c4205868b2816/LICENSE_ASSETS.md)，需要单独下载官方原包。Gradle Wrapper 沿用其自身许可。
