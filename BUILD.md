# Dynamics 1.0.0 · 源码与本机构建

目标为 Minecraft Java 26.4.1 的 Fabric 客户端与内置单人服务器。源码以 UTF-8 编写。运行环境和使用方法见随附中文安装说明。

## 用已安装的游戏编译

此版本本机游戏 JAR 带有具名类。构建脚本直接读取启动器 JSON 列出的依赖和 Fabric API 内嵌模块，使用 Java 25 的 javac 和 jar 编译。无需下载其他物理引擎，无需 Gradle。游戏、依赖、贴图、声音与光影均不打包。

使用 PowerShell 7，在解压后的项目根目录执行下列命令。

```powershell
./build.ps1
```

本机默认目录为 %APPDATA%\.minecraft，版本子目录为 26.4.1-Fabric 0.20.1，运行时为 runtime\java-runtime-epsilon。另一个同结构的 Windows x64 实例可以覆盖路径。

```powershell
./build.ps1 -Root 'D:\Games\.minecraft' -Version '26.4.1-Fabric 0.20.1' -Jdk 'D:\JDK25'
```

实例需要具备该版本同名 .jar、合并后的 .json、libraries 以及实例 mods 下的 fabric-api-0.170.0+26.4.1.jar。输出在 build/Dynamics-1.0.0.jar。脚本不会自动安装。构建时间戳可能造成重打包的文件哈希不同。

## 代码地图

- Dynamics.java 注册 Fabric 客户端、内置服务器事件和命令，监听成功破坏与爆炸后的实际变更。
- Solver.java 负责方块白名单、邻接搜索、0–1 广度优先承重与限额结算。多个任务排队，超出计算范围时保留原结构。
- Effects.java 通过有界队列接收不可变事件。临时 BlockDisplay 使用负 ID，客户端模拟重力、旋转、反弹、休眠、消散和镜头冲击。
- Scene.java 保存本次演示舞台的方块记录和断裂顺序。演示不调用原版 TNT，因此不会主动炸毁周围地形。
- Settings.java 负责配置读取、数值限幅与预设。
- mixin 中的适配代码只针对本机 26.4.1。若迁移版本，请核对爆炸回调、Camera 和 Display 签名。
- resources 中有 Fabric 清单和 Mixin 配置。

## 测试代码隔离

lab/ 是独立的本机测试模组，仅为复现实验保留。使用 -Lab 参数可额外编译 build/lab.jar。本体既不引用它，也不会读取测试指令文件、自动建世界、录屏或调用垃圾回收。**不要在日常游戏实例安装 lab.jar**。该工具会自动进入或创建名为 Stage 的测试世界，从独立实例的 action 文件读取测试指令并改动世界。只可在自己控制的空白游戏目录中使用。原始视频数据每秒约 249 MB。

单次场景可直接在空白创造世界用安装说明中的游戏命令复测。自动化测量在渲染尾部用 System.nanoTime 记录时间，用原版 Screenshot API 异步读取 RGBA。音频由测试进程单独输出至 OpenAL Soft Wave File Writer。CSV 中的 audio_bytes 是录制时该 WAV 文件的字节位置。

## 复现承重试验

按[玩家说明](PLAY.md)手动验证。若需复用自动化，用全新的 `run/` 作为隔离实例目录，将该客户端输出重定向到与 run 同级的 `final.log`，在它们的父目录执行 `py lab/verify.py`。此命令调用同目录里的 act、test 与 stats 模块，会修改 Stage 测试世界、放置 TNT 并采样帧间隔。不要对日常存档运行。
