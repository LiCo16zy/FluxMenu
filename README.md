# FluxMenu

服务端 IMGUI 风格 UI 库：`TextDisplay` 渲染 + 资源包字形图片，玩家私有可见。

- `core/`：纯 Java（只依赖 JOML）——屏幕基、命中、布局、绘制指令、IMGUI 门面
- `paper/`：Paper 适配——实体池、会话/锚点、资源包生成、命令

## 构建

```bash
gradle build          # 产物 paper/build/libs/FluxMenu-<version>.jar
```

要求 JDK 21+、Gradle 9.x；编译目标 Java 21。

## 运行

1. 把 jar 放进 `plugins/`；
2. 图片放到 `plugins/FluxMenu/images/`（或在 config 里写绝对路径），插件会生成
   `plugins/FluxMenu/pack/FluxMenu-Pack.zip`；
3. 把这个 zip 用 HTTP 提供出去，然后设置 `server.properties`：

```properties
resource-pack=http://<host>:<port>/FluxMenu-Pack.zip
resource-pack-sha1=<日志里打印的 sha1>
```

## 命令

| 命令 | 作用 |
|---|---|
| `/fluxmenu` | 打开面板 |
| `/fluxmenu close` | 关闭 |
| `/fluxmenu pack` | 打印资源包路径 / sha1 |
| `/fluxmenu reload-images` | 重新扫描图片并打包 |
| `/fluxmenu stats` | 会话数 / 实体数 |

## 状态

| 版本 | 内容 |
|---|---|
| v0.2 | core/paper 双模块、字形图片通道、屏幕门控、每玩家实体 |
| v0.3 | GIF、资源包状态门控、Interaction 点击门 |
| v0.4 | 跟随模式、实体预算、合图 |
| v0.5 | YAML 菜单 + 文档 |

## 许可

MIT。矩形/三角形的实体实现常量来自 FluxUI（MIT, wiyuka），详见 `THIRD_PARTY_NOTICES.md`。
