# 自定义 UI 教程（服主向）

不用写代码，用 YAML + 图片就能做菜单。本文以 `plugins/FluxMenu` 为例。

## 1. 目录

```
plugins/FluxMenu/
├─ config.yml          运行参数
├─ images/             你的图片（png/jpg/jpeg/gif）
├─ menus/              YAML 菜单（自带 shop.yml 示例）
└─ pack/               生成出来的资源包（FluxMenu-Pack.zip）
```

## 2. 准备图片

1. 把图丢进 `images/`；
2. 单张建议 ≤512px（`max-image-size`，超过自动等比缩小）；
3. 一次最多打包 `max-images` 张（默认 12，私有码位有限）；
4. GIF 会被拆成帧（最多 24 帧），每帧一个码位；
5. 支持 png / jpg / jpeg / gif，webp 不支持（日志会提示跳过）。

图片文件名就是菜单里引用的 `source`，例如 `logo.png`。

## 3. 下发资源包

生成后把 `plugins/FluxMenu/pack/FluxMenu-Pack.zip` 放到任意 HTTP 服务上，然后：

```properties
resource-pack=http://你的地址/FluxMenu-Pack.zip
resource-pack-sha1=控制台日志里的 sha1
```

玩家接受后才会看到图片；没接受时插件自动隐藏图片，只显示文字。

## 4. 写一个菜单

`menus/shop.yml`：

```yaml
title: 示例商店
x: -2.1        # 屏幕左上角（局部坐标，方块）
y: 1.1
width: 3.6     # 背景宽
height: 1.9    # 背景高
background: true

widgets:
  - type: text
    id: welcome
    text: "§7欢迎光临"
    x: 0.15
    y: -0.12
    scale: 0.5

  - type: image
    id: pic
    source: "logo.png"
    x: 2.1
    y: -0.3
    w: 1.4

  - type: imageRow
    id: row
    sources: ["a.png", "b.jpg"]
    x: 0.15
    y: -1.35
    w: 1.5

  - type: button
    id: buy
    text: "§f购买"
    x: 0.15
    y: -0.8
    action: "message: &a购买成功"

  - type: button
    id: close
    text: "§f离开"
    x: 1.3
    y: -0.8
    action: "close"
```

### 字段

| 字段 | 类型 | 说明 |
|---|---|---|
| `type` | text / button / rect / image / imageRow / nineSlice | 控件类型 |
| `id` | 字符串 | 唯一（复用实体用，别重复） |
| `text` | 字符串 | 文本/按钮文字，支持 `§` 颜色 |
| `source` | 文件名 | 单图 |
| `sources` | 文件名列表 | 一行多图 |
| `x` / `y` | 数字 | 相对菜单左上角，y 向下 |
| `w` / `h` | 数字 | 宽/高（rect 用 w/h，图片用 w） |
| `scale` | 数字 | 文本缩放，默认 0.5 |
| `action` | 字符串 | 点击动作，见下 |

### 动作

| 写法 | 效果 |
|---|---|
| `close` | 关闭菜单 |
| `message: &a文本` | 给玩家发消息 |
| `command: spawn` | 以玩家身份执行命令 |
| `console: say %player% 买了东西` | 控制台执行，`%player%` 替换 |
| `sound: ui.button.click` | 播放音效 |

### 九宫格（可拉伸面板）

1. 图片命名成 `xxx.9.png`；
2. 在 `images/nine-slice.yml` 里写切边像素：

```yaml
panel.9.png: 16
```

3. 菜单里：

```yaml
  - type: nineSlice
    id: panel
    source: "panel.9.png"
    x: 0.1
    y: -0.05
    w: 2.4
    h: 1.2
    scale: 0.16     # 四角的世界单位边长
```

## 5. 打开与调试

```
/fluxmenu menu shop     打开 menus/shop.yml
/fluxmenu open          打开演示界面
/fluxmenu close         关闭
/fluxmenu pack          查看资源包路径与 sha1
/fluxmenu reload-images 改完图片后重新打包
/fluxmenu stats         看实体数
```

## 6. 常见问题

| 现象 | 原因 |
|---|---|
| 图片位置是空白/紫黑块 | 资源包没接受，或 sha1 不匹配 |
| 图变形 | 宽高比固定，`w` 决定大小，`h` 自动算 |
| 文字重叠/超框 | 文本宽度是估算，留点边距 |
| 一堆图卡 | 用 `imageRow` 合成一行；一屏 ≤150 实体 |
| 改图后玩家看到旧的 | 重新 `/fluxmenu reload-images`，并更新 server.properties 的 sha1 |
