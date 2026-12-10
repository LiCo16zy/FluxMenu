# FluxMenu

服务端 UI 框架（IMGUI 风格），基于 [FluxUI](https://github.com/wiyuka-owo/FluxUI)（MIT，wiyuka）的渲染核心，补上画布、资源包与产品级生命周期。

**当前版本 v0.1 —— 技术验证版**：能进服看到一块可点击的 IMGUI 面板，证明整条链路（渲染 / 输入 / 每玩家隔离 / 资源回收）可行。

## 现状

| 能力 | 状态 |
|---|---|
| TextDisplay 渲染（文本/矩形/三角形） | ✅ |
| 玩家私有实体（`showEntity`） | ✅ |
| 射线悬停 + 左/右键点击 | ✅ |
| 自动排版（窗口/换行/同行） | ✅ |
| 原生插值动画 | ✅ |
| 画布（`pixels-per-block` / 距离归一化） | ⏳ v0.2 |
| 资源包图片/GIF | ⏳ v0.2 |
| 命中区域优先级 / Interaction 精确点击 | ⏳ v0.3 |
| 鼠标模式（相机劫持） | ⏳ 单独立项 |

## 目录

```
src/main/java/com/wiyuka/fluxUI/renderer/   FluxUI 核心（vendor，MIT）
  Flux.java                                 矩阵栈 / 屏幕 / 布局 / 控件 / 射线命中
  BukkitUIPool.java                         实体池（已加 per-player 可见性等补丁）
src/main/java/io/fluxmenu/
  FluxMenuPlugin.java                       宿主：会话、tick、输入桥、命令
  ui/TestPanel.java                         测试面板（声明式 UI 示例）
```

## 构建

```bash
# 需要 JDK 21+ 与 Gradle 9.x
gradle build
# 产物 build/libs/FluxMenu-0.1.0.jar
```

## 本地跑起来看效果

```bash
mkdir server && cd server
# 放入 paper-1.21.8.jar，创建 eula.txt（eula=true）
# server.properties: online-mode=false
java -Xmx2G -jar paper-1.21.8.jar --nogui
# 另开窗口：把 build/libs/FluxMenu-0.1.0.jar 放进 plugins/ 后重启
```

进服后会自动打开测试面板（`config.yml: auto-open-on-join`），也可以 `/fluxmenu` 重新打开、`/fluxmenu close` 关闭、`/fluxmenu stats` 查看实体数。

> 客户端版本比服务端新时（例如 26.x 客户端连 1.21.8 服务端），加一个 ViaVersion 即可，不需要改插件。

## 实机验证记录（v0.1）

| 项 | 结果 |
|---|---|
| 服务端 | Paper 1.21.8 build 60，JDK 25 |
| 进服 | 自动打开面板，世界内出现 **35 个 TextDisplay** |
| 退出 | 会话销毁后 **0 个残留实体** |
| 日志 | 无异常（含 10 秒连续渲染） |
| 构建 | Gradle 9.1 + JDK 25，`--release 21` |

## 开发自己的 UI（三步）

```java
// 1) 写渲染逻辑：每 tick 调用一次，声明你要什么
public void render(Flux ui, Player player) {
    ui.screen(loc, xAxis, yAxis, zAxis, "my:screen");
    ui.beginWindow("我的面板", 0, 0);
    if (ui.button("btn_ok", "确定")) player.sendMessage("ok");
    ui.text("txt_hint", "动态内容也必须给固定 id");
    ui.endWindow();
    ui.endScreen();
}

// 2) 交给宿主：一个玩家一个 Flux 实例
Flux ui = new Flux(player.getUniqueId(), f -> render(f, player));

// 3) 每 tick 驱动（宿主已封装）
ui.updatePlayerRay(uuid, eye, direction);
ui.tick();
```

> 注意：同一个控件的 id 必须稳定；用 `"第" + n + "行"` 当 id 会每帧重建实体。

## 许可

- 本仓库代码：待定（发布前确认）。
- `com.wiyuka.fluxUI.renderer.*` 来自 FluxUI，MIT License，版权归 wiyuka，见 `LICENSE` 与文件头。
- ArcMenu 仅作技术路径参考，**未复制任何代码**。
