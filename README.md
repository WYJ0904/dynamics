# Dynamics 1.0.0

Minecraft 单人世界的结构失效、冲击波与碎块效果。

Structural failure, impact waves and debris for Minecraft single-player.

[发行包](https://github.com/WYJ0904/dynamics/releases/tag/v1.0.0-oss.1) · [源码](https://github.com/WYJ0904/dynamics) · [官网](https://www.thewyj.uk)

## 安装

解压 `Dynamics-1.0.0.zip`，将其中的 `Dynamics-1.0.0.jar` 放进独立实例的 `mods`。需要 Fabric API 0.170.0+26.4.1。详见[承重规则与场景命令](PLAY.md)。

## 构建与验证

Windows x64，Minecraft Java 26.4.1，Fabric Loader 0.20.1 和 JDK 25。详见 [构建步骤](BUILD.md)。仅在隔离实例和可丢弃的新存档中测试，切勿在日常存档运行测试模组。 PowerShell 7 运行 `./build.ps1`，将生成的 Dynamics JAR 放进测试实例的 mods 目录，用小型结构验证冲击效果。

## 许可与维护

Original software by WYJ0904 — [https://www.thewyj.uk](https://www.thewyj.uk)

原创软件采用 [AGPL-3.0-only](LICENSE)，保留 [NOTICE](NOTICE) 中的署名与来源声明。历史 MIT 授权仍然有效。详见[署名示例](ATTRIBUTION.md)、[素材许可](ASSETS.md)及[第三方致谢](THIRD_PARTY_NOTICES.md)。

[贡献指南](CONTRIBUTING.md) · [私下报告安全问题](SECURITY.md)
