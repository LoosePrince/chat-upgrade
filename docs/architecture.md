# 项目架构

## 定位

Chat Upgrade 是 Minecraft 富媒体聊天模组，支持 Fabric、NeoForge、26.1.x、26.2.x、26.3.x、26.4.x 和 26.4.1。功能范围包括：

- 文本、行内表情、图片、音频和视频的聊天展示。
- 文件、剪贴板和 URL 媒体发送。
- 结构化消息、附件 metadata、回复和撤回。
- 服务端媒体存储、上传和分块下发。
- 对旧客户端和 vanilla 客户端的文本降级。

## 分层

```mermaid
flowchart TB
    A[ChatScreen / ChatComponent] --> B[Pipeline Gate]
    B --> C[输入与发送]
    B --> D[入站协议解析]
    C --> E[服务端路由]
    E --> D
    D --> F[RichChatStateStore]
    F --> G[TimelineProjector]
    G --> H[LayoutEngine]
    H --> I[ChatScene]
    I --> J[Renderer]
    K[配置与设置草稿] --> L[AppearanceSnapshot]
    L --> H
```

### 客户端

| 模块 | 主要职责 |
| --- | --- |
| `client/ui/chat/input` | composer、附件草稿、回复目标和发送批次。 |
| `client/ui/chat/state` | 消息事实、入站记录、撤回状态和 timeline 投影。 |
| `client/ui/chat/viewport` | 布局、滚动、媒体节点和命中框。 |
| `client/ui/chat/scene` | 不可变单帧场景和 TAKEOVER renderer。 |
| `client/ui/chat/interaction` | 手势、消息菜单和类型化动作。 |
| `client/media` | 图片、音频、视频加载与播放。 |
| `client/upload` | 第三方和服务端上传路由。 |
| `client/mixin` | 将 Minecraft 生命周期接入公共管线；不承载业务规则。 |

### 服务端与协议

| 模块 | 主要职责 |
| --- | --- |
| `net` | payload、schema 模型、编解码和协议限制。 |
| `server/ServerChatRouteService` | 校验提交、补齐可信身份/时间/消息 ID，并按能力分发。 |
| `server/ServerMediaService` | 上传会话、媒体请求和分块下发。 |
| `server/ServerAttachmentService` | 附件 metadata 写入和查询。 |
| `server/store` | 内存或磁盘媒体存储。 |

### 统一 Minecraft 接口层

`com.chat.upgrade.mc` 是公共代码访问 Minecraft 的唯一入口。业务类、状态层、布局、渲染、输入、媒体、命令和服务端路由都通过该包中的包装类型工作，不再直接引用 `net.minecraft.*` 或 `com.mojang.blaze3d.*`。版本差异（26.1/26.2/26.3/26.4/26.4.1）集中在包装类的 `//? if ...` 分支中，业务代码不感知版本。

| 包装 | 覆盖范围 |
| --- | --- |
| `McText`、`McStyle`、`McFormatting`、`McClickEvent`、`McHoverEvent`、`McFormattedText` | 文本、样式、点击/悬停事件和格式化序列。 |
| `McGraphics`、`McFont`、`McPose`、`McPipeline`、`McPipelines`、`McColor`、`McGeometry` | GUI 绘制、字体、姿态、渲染管线和颜色。 |
| `McTexture`、`McTextures`、`McResourceId`、`McImage` | 纹理注册、资源标识和图片。 |
| `McInput`、`McMouseEvent`、`McKeyEvent`、`McCharEvent`、`McPreeditEvent`、`McEditBox` | 输入常量、事件和编辑框。 |
| `McClient`、`McClientPlayer`、`McClientLevel`、`McClientConnection`、`McWindow`、`McTeam`、`McSound`、`McPlayerInfo`、`McMessageSignature` | 客户端实例、玩家、连接、窗口、队伍和声音。 |
| `McServer`、`McServerPlayer`、`McPlayerList` | 服务端实例、玩家和玩家列表。 |
| `McI18n`、`McUtil`、`McMath`、`McChatGraphics` | 本地化、平台工具、数学和聊天图形访问。 |

以下位置是明确的适配边界，允许直接引用 Minecraft 类型，但不得承载业务规则：

- `com.chat.upgrade.mc`：版本包装实现。
- `client/mixin`、`mixin`、`client/mixininterface`：Mixin 注入、访问器和 Mixin 接口。
- `client/ui/screen`、`client/ui/settings/StandardColorPicker`：`Screen` 子类及其生命周期签名。
- `client/ui/chat` 中直接处理 `GuiMessage.Line`、`ChatComponent` 或 `ActiveTextCollector` 的聊天行桥接类：`ChatUpgradeChatPipelineGate`、`ChatUpgradeInlineImageInteraction`、`InlineEmojiHudPaint`、`UpgradeHudInlinePaint`、`UpgradePhantomHudLayout`、`UpgradeChatHudSync`。
- `client/MinecraftGuiBridge`：GUI/HUD 版本桥接。
- `platform/net`、`net`：payload 编解码和网络注册边界。
- `src/fabric`、`src/neoforge`：加载器入口、命令/网络适配器和平台服务实现。

### 加载器

`src/common` 只依赖平台抽象和 `com.chat.upgrade.mc`；`src/fabric` 和 `src/neoforge` 分别实现入口、命令、网络注册和发送。`Platform.bootstrap(...)` 必须在公共逻辑读取配置目录或服务端状态之前完成。

## 两种运行模式

- `TAKEOVER`：文本和附件进入统一状态层，布局结果同时生成绘制区域和命中区域。原版 `EditBox` 仍负责文本、焦点、历史、命令建议和提交桥接。
- `COMPAT_TEXT_VANILLA`：无附件纯文本尽量使用原版输入和显示；结构化附件、bracket 和媒体增强仍走兼容入口。

兼容模式不是第二套完整聊天 UI；它的目标是减少普通文本与其它聊天模组的冲突。

## 状态与坐标不变量

```text
Ingress -> StateStore(newest-first) -> Timeline(oldest-first)
        -> Layout -> Scene -> Renderer
```

- 状态层保存消息是什么，不保存消息画在哪里。
- layout 一次生成文本、媒体、背景和 hit box 的坐标；renderer 不二次推断水平偏移。
- surface 使用 GUI 绝对坐标，消息节点使用内容局部坐标。
- scissor、pose 和 Minecraft 生命周期由 mixin 管理，业务逻辑放在普通类中。
- 配置编辑通过 baseline/draft 预览，只有保存才替换持久化配置。

## 目录与构建关系

```text
src/common/      公共实现和测试
src/fabric/      Fabric 实现
src/neoforge/    NeoForge 实现
buildSrc/        Java 源码合并与版本预处理
gradle/targets/  每个 Minecraft 目标的依赖和发布开关
```

Stonecutter 根据 `settings.gradle.kts` 注册目标。新增目标时必须同时增加 properties、依赖坐标、运行验证和本目录中的支持矩阵；不要只修改文档中的版本号。