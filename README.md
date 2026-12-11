# FluxMenu

服务端 IMGUI 风格 UI 库：`TextDisplay` 渲染 + 资源包字形图片（PNG/GIF），玩家私有可见。

- `src/main/java/io/fluxmenu/core/`：纯 Java（只依赖 JOML）——屏幕基、射线命中、布局、绘制指令、IMGUI 门面
- `src/main/java/io/fluxmenu/paper/`：Paper 适配——实体池、会话/锚点、资源包生成、YAML 菜单、命令
- 单模块构建；`checkCorePurity` 任务保证 `core` 包不出现 `org.bukkit`

## 构建

```bash
gradle build          # 产物 build/libs/FluxMenu-<version>.jar
```

要求 JDK 21+、Gradle 9.x；编译目标 Java 21。

## 运行

1. 把 jar 放进 `plugins/`；
2. 图片放进 `plugins/FluxMenu/images/`，插件会生成 `plugins/FluxMenu/pack/FluxMenu-Pack.zip`；
3. 用 HTTP 提供这个 zip，然后配置 `server.properties`：

```properties
resource-pack=http://<host>:<port>/FluxMenu-Pack.zip
resource-pack-sha1=<日志里的 sha1>
```

4. 进服自动打开演示界面；`/fluxmenu menu shop` 打开 YAML 示例菜单。

## 命令

| 命令 | 作用 |
|---|---|
| `/fluxmenu` / `open` | 打开演示面板 |
| `/fluxmenu menu <名字>` | 打开 `menus/<名字>.yml` |
| `/fluxmenu close` | 关闭 |
| `/fluxmenu pack` | 资源包路径 / sha1 |
| `/fluxmenu reload-images` | 重新扫描图片并打包 |
| `/fluxmenu stats` | 会话数 / 实体数 / 资源数 |

## 状态

| 版本 | 内容 |
|---|---|
| v0.2 | core/paper 双模块、字形图片通道、屏幕门控、每玩家实体 |
| v0.3 | GIF 帧动画、资源包状态门控、Interaction 点击门（默认关） |
| v0.4 | 跟随模式、实体预算告警、`imageRow` 一行多图 |
| v0.5 | YAML 菜单 + 开发者手册 / 自定义 UI 教程 |

文档：[开发者手册](docs/开发者手册.md) · [自定义 UI 教程](docs/自定义UI教程.md)

## 许可

MIT。矩形/三角形的实体实现常量来自 FluxUI（MIT, wiyuka），详见 `THIRD_PARTY_NOTICES.md`。
