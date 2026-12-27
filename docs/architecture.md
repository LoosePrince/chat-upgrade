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
    I --> J[UiRuntime / UiRegistry]
    J --> M[UiModule: builtin views]
    M --> N[UiRenderer: XML/CSS]
    K[配置与设置草稿] --> L[AppearanceSnapshot]
    L --> H
```

### 客户端

| 模块 | 主要职责 |
| --- | --- |
| `ui/api` | 标准 UI 注册与渲染 API：`UiModule`、`UiRegistrar`、`UiRegistry`、`UiRuntime`、`UiDocument`、`UiNode`、`UiSurfaceRenderer` 等。 |
| `ui/document` | XML/CSS 解析、文档加载与合并、资源文档提供器。 |
| `ui/style` | 选择器、表达式、属性访问、样式级联与计算样式。 |
| `ui/layout` | 布局引擎、布局节点/盒、bounds、长度和 repeat 展开。 |
| `ui/render` | 通用节点渲染、内置节点类型、绘制原语、纹理图集和渲染管线。 |
| `ui/binding` | 绑定上下文、绑定函数和绑定注册表。 |
| `ui/action` | 动作上下文、动作处理器、命中与动作注册表。 |
| `feature/ui` | 本模组内置 UI 模块：`ChatUpgradeUiModule` 通过标准注册接口注册全部内置文档、样式、绑定、节点类型和视图；`UiDocuments` 维护文档 ID 与资源路径映射。 |
| `feature/ui/view` | 内置 UI 视图（`*View`），只负责数据绑定、动作分发和调用标准渲染入口；不包含具体界面的绘制、布局或样式。 |
| `feature/chat/input` | composer、附件草稿、回复目标、发送批次及输入相关布局/命中状态。 |
| `feature/chat/state` | 消息事实、入站记录、撤回状态和 timeline 投影。 |
| `feature/chat/viewport` | 布局、滚动、媒体节点和命中框。 |
| `feature/chat/scene` | 不可变单帧场景，供标准 UI 渲染和交互共同消费。 |
| `feature/chat/interaction` | 手势、消息菜单和类型化动作。 |
| `feature/chat/surface` | 聊天 surface 控制器、面板几何、外观运行时和偏好。 |
| `feature/chat/notification` | 提及通知服务。 |
| `feature/settings` | 设置面板、分类、选项和颜色选择器。 |
| `feature/screen` | 聊天详情、图片/视频预览等 `Screen` 子类。 |
| `feature/media` | 图片、音频、视频加载与播放，以及媒体插件引导。 |
| `feature/emoji` | 表情目录、缓存和 Twikoo Owo 注册。 |
| `feature/upload` | 第三方和服务端上传路由。 |
| `feature/history` | 聊天历史会话与存储。 |
| `feature/net` | 客户端服务端媒体网络协议实现。 |
| `bootstrap` | 客户端启动、配置运行时、命令、格式化和 GUI 桥接。 |
| `mixin/client` | 将 Minecraft 客户端生命周期接入公共管线；不承载业务规则。 |
| `mixin/common` | 通用 Mixin 注入。 |
| `mixin/access` | Mixin 访问器接口。 |

### 服务端与协议

| 模块 | 主要职责 |
| --- | --- |
| `protocol` | payload、schema 模型、编解码和协议限制。 |
| `server/ServerChatRouteService` | 校验提交、补齐可信身份/时间/消息 ID，并按能力分发。 |
| `server/ServerMediaService` | 上传会话、媒体请求和分块下发。 |
| `server/ServerAttachmentService` | 附件 metadata 写入和查询。 |
| `server/store` | 内存或磁盘媒体存储。 |

### 统一 Minecraft 接口层

`com.chat.upgrade.api.mc` 是公共代码访问 Minecraft 的唯一入口。业务类、状态层、布局、渲染、输入、媒体、命令和服务端路由都通过该包中的包装类型工作，不再直接引用 `net.minecraft.*` 或 `com.mojang.blaze3d.*`。版本差异（26.1/26.2/26.3/26.4/26.4.1）集中在包装类的 `//? if ...` 分支中，业务代码不感知版本。

| 子包 | 覆盖范围 |
| --- | --- |
| `api/mc/text` | `McText`、`McTextColor`、`McStyle`、`McFormatting`、`McClickEvent`、`McHoverEvent`、`McFormattedText`、`McFormattedSequence`、`McFormattedSink`、`McFontDescription`、`McMessageSignature`、`McClickAction`、`McHoverAction`、`McFont`。 |
| `api/mc/render` | `McGraphics`、`McChatGraphics`、`McPose`、`McPipeline`、`McPipelines`、`McColor`、`McGeometry`、`McTexture`、`McTextures`、`McImage`。 |
| `api/mc/input` | `McInput`、`McMouseEvent`、`McKeyEvent`、`McCharEvent`、`McPreeditEvent`、`McCursor`。 |
| `api/mc/client` | `McClient`、`McClientPlayer`、`McClientLevel`、`McClientConnection`、`McPlayerInfo`、`McEditBox`、`McWindow`、`McI18n`、`McResourceId`。 |
| `api/mc/server` | `McServer`、`McServerPlayer`、`McPlayerList`、`McTeam`。 |
| `api/mc/util` | `McUtil`、`McMath`、`McSound`。 |

以下位置是明确的适配边界，允许直接引用 Minecraft 类型，但不得承载业务规则：

- `com.chat.upgrade.api.mc`：版本包装实现。
- `com.chat.upgrade.mixin.client`、`com.chat.upgrade.mixin.common`、`com.chat.upgrade.mixin.access`：Mixin 注入、访问器和 Mixin 接口。
- `com.chat.upgrade.feature.screen`、`com.chat.upgrade.feature.settings.StandardColorPicker`：`Screen` 子类及其生命周期签名。
- `com.chat.upgrade.feature.chat` 中直接处理 `GuiMessage.Line`、`ChatComponent` 或 `ActiveTextCollector` 的聊天行桥接类：`ChatUpgradeChatPipelineGate`、`ChatUpgradeInlineImageInteraction`、`UpgradePhantomHudLayout`、`UpgradeChatHudSync`。
- `com.chat.upgrade.bootstrap.MinecraftGuiBridge`：GUI/HUD 版本桥接。
- `com.chat.upgrade.api.platform.net`、`com.chat.upgrade.protocol`：payload 编解码和网络注册边界。
- `src/fabric`、`src/neoforge`：加载器入口、命令/网络适配器和平台服务实现。

### 加载器

`src/common` 只依赖平台抽象和 `com.chat.upgrade.api.mc`；`src/fabric` 和 `src/neoforge` 分别实现入口、命令、网络注册和发送。`Platform.bootstrap(...)` 必须在公共逻辑读取配置目录或服务端状态之前完成。

## 配置驱动 UI

本模组自身也作为标准 UI 模块运行，Java 只保留通用 UI 引擎（加载、解析、布局、样式、渲染、事件分发）和功能动作/数据绑定，不包含具体界面的绘制、布局或样式：

- `ChatUpgradeUiModule` 实现 `UiModule`，在客户端启动时通过 `UiRegistry.registerModule(...)` 注册。
- 模块通过 `UiRegistrar` 注册全局样式、文档提供器、绑定函数、动作处理器、通用节点类型和 surface 渲染器。
- 核心代码只调用 `UiRuntime.renderSurface(UiDocuments.X, ...)`、`UiRuntime.dispatchPointer(...)`、`UiRuntime.dispatchScroll(...)` 和 `UiRuntime.hitTest(...)`；surface 到 `*View` 的映射由内置模块注册。
- 内置文档位于 `assets/chatupgrade/ui/`：根目录 `theme.css`，以及按领域分组的 `chat/`、`settings/`、`media/`、`input/`、`hud/` 目录；共 25 个 `<document>.ui.xml` 和 25 个 `<document>.css`。文档 ID 保持稳定，`UiDocuments` 维护 ID 到分组资源路径的映射。结构、布局、样式和交互全部由这些文档描述。
- 动态列表使用 `repeat`/`repeat-as`；动态状态使用绑定；交互使用 `action`/`action-scroll`；布局使用 CSS flex/absolute/popup/centered/fill/calc/min/max/clamp。
- 通用引擎提供 `text`、`image`、`icon`、`button`、`tooltip`、`progress`、`gradient`、`scrollbar`、`slider` 等通用节点；`chat:edit-box` 仅作为原版 `EditBox` 控件的通用适配节点。
- 外部配置位于 `config/chat-upgrade/ui/`，保持扁平覆盖路径兼容：可覆盖内置文档、提供 `theme.css`、新增文档或通过 `overrides/` 合并节点。
- 解析或渲染失败时保留上一份可用文档并记录日志，不使客户端崩溃。

## 两种运行模式

- `TAKEOVER`：文本和附件进入统一状态层，布局结果同时生成绘制区域和命中区域。原版 `EditBox` 仍负责文本、焦点、历史、命令建议和提交桥接。
- `COMPAT_TEXT_VANILLA`：无附件纯文本尽量使用原版输入和显示；结构化附件、bracket 和媒体增强仍走兼容入口。

兼容模式不是第二套完整聊天 UI；它的目标是减少普通文本与其它聊天模组的冲突。

## 状态与坐标不变量

```text
Ingress -> StateStore(newest-first) -> Timeline(oldest-first)
        -> Layout -> Scene -> UiRuntime.renderSurface -> UiRegistry -> *View -> UiRenderer (XML/CSS)
```

- 状态层保存消息是什么，不保存消息画在哪里。
- layout 一次生成文本、媒体、背景和 hit box 的坐标；视图和 renderer 不二次推断水平偏移。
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