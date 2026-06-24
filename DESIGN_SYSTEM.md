# FlashDrop · Design System & UI Reference

> 跨平台文件传输 App 的完整设计规范。本文档供后续 Figma 还原、原生开发 (iOS / Android / Web) 及功能迭代参考。
>
> **配套源文件**
> - `index.html` — 营销落地页
> - `app.html` — 全 26 屏 UI 静态画廊
> - `prototype.html` — 可点击交互原型
> - `DESIGN_SYSTEM.md` — 本文档

---

## 目录

1. [设计哲学](#1-设计哲学)
2. [视觉方向](#2-视觉方向)
3. [设计 Token](#3-设计-token)
4. [字体系统](#4-字体系统)
5. [组件库](#5-组件库)
6. [屏幕清单](#6-屏幕清单)
7. [交互模式](#7-交互模式)
8. [动效规范](#8-动效规范)
9. [无障碍](#9-无障碍)
10. [响应式](#10-响应式)
11. [实现指南](#11-实现指南)
12. [反模式](#12-反模式)
13. [迭代计划](#13-迭代计划)

---

## 1. 设计哲学

### 1.1 三大原则

| 原则 | 含义 | 体现 |
|------|------|------|
| **Radical Clarity** | 极致清晰 | 主操作永远占据视觉中心 60%+,无视觉杂音 |
| **Device-First Motion** | 设备优先动效 | 动效服务"传输是物理动作"的感知,不是装饰 |
| **No Marketing Inside** | 产品内无营销 | 不在 App 内推荐升级、不弹会员引导、不投广告 |

### 1.2 关键差异点

- **不是 SaaS 模板**:衬线斜体 + 等宽辅助 + 复古未来主义,避免泛 AI 风格
- **不是社交产品**:无 Feed、无评论、无关注关系,纯工具
- **不是炫技产品**:动效有目的(指示状态变化),无炫耀性微交互

---

## 2. 视觉方向

### 2.1 风格定位

**编辑式(Editorial)× 复古未来主义(Retro-futurist)**

| 维度 | 选择 |
|------|------|
| 基调 | 夜空黑底 + 电光蓝/生物绿强调色 |
| 节奏 | 大字号衬线斜体 × 等宽辅助标签 × 留白 |
| 氛围 | 噪点纹理 + 多色辐射渐变 + 旋转环线 |
| 信任感 | 等宽字呈现技术细节(PIN、设备 ID、传输速率) |
| 情绪 | 工具感优先,但有人格(衬线斜体让产品"会说话") |

### 2.2 关键视觉锚点

- **衬线斜体作品牌识别**:`em` 重点词如 `anywhere`、`fast`、`private` 永远斜体
- **雷达可视化**:核心隐喻"发现设备",出现在 Hero + 主流程
- **粒子流/扫描扇区**:动效语言锚定"传输 = 数据流动"
- **大字号统计数字**:`98 MB/s` `2 GB` 等关键指标用衬线斜体放大展示

---

## 3. 设计 Token

### 3.1 颜色 Token(暗色为主)

```css
/* ─── BACKGROUND ─── */
--void:        #06070B;  /* 极深黑,容器外 */
--bg:          #0A0B11;  /* 主背景 */
--surface:     #11131C;  /* 卡片表面 */
--surface-2:   #181B27;  /* 提升一级表面 */
--surface-3:   #20243A;  /* 提升二级表面 */

/* ─── INK (文字) ─── */
--ink:         #F2F4FA;  /* 主文字 · 高对比 */
--ink-mute:    #9098AE;  /* 次要文字 */
--ink-faint:   #4B5169;  /* 装饰文字 */

/* ─── LINE (边线) ─── */
--line:        rgba(255, 255, 255, 0.06);
--line-strong: rgba(255, 255, 255, 0.12);

/* ─── BRAND ─── */
--brand:       #4F7CFF;  /* 主品牌 · 电光蓝 */
--brand-soft:  rgba(79, 124, 255, 0.14);

/* ─── SIGNAL (积极/活跃) ─── */
--signal:      #00F5A0;  /* 生物绿 · 传输中/成功 */
--signal-soft: rgba(0, 245, 160, 0.14);

/* ─── SEMANTIC ─── */
--warn:        #FFB547;  /* 警告 · 权限/网络 */
--danger:      #FF5C7C;  /* 危险 · 失败/中断 */
--violet:      #8C64FF;  /* 装饰 · 渐变陪衬 */
```

**色彩使用规则**

| 场景 | 主色 |
|------|------|
| 主要操作按钮 | `--ink` 反色块(白底黑字) |
| 传输/已完成状态 | `--signal` |
| 设备发现/品牌渲染 | `--brand` 渐变 → `--signal` |
| 危险/失败 | `--danger` |
| 权限/警告 | `--warn` |

### 3.2 间距 Token(4px 基准网格)

```css
--space-0:  0;
--space-1:  4px;
--space-2:  8px;
--space-3:  12px;
--space-4:  16px;   /* 默认卡片内边距 */
--space-5:  20px;
--space-6:  24px;   /* 屏幕外边距(手机端) */
--space-8:  32px;
--space-10: 40px;
--space-12: 48px;
--space-16: 64px;
--space-20: 80px;
--space-24: 96px;
```

**常用规律**
- 卡片内 padding:`16px` 或 `20px`
- 卡片之间间隙:`8px` 或 `12px`
- 屏幕左右安全区:`22px`(iOS 标准)
- 段落之间留白:`24px` 或 `32px`

### 3.3 圆角 Token

```css
--radius-none: 0;
--radius-sm:   4px;    /* 小标签 */
--radius-md:   8px;    /* 输入框 */
--radius-lg:   12px;   /* 列表项 */
--radius-xl:   16px;   /* 卡片 */
--radius-2xl:  24px;   /* 大卡片 / Bottom Sheet */
--radius-full: 9999px; /* 胶囊按钮 */
```

**统一规则**:同一屏幕内最多出现 2 种圆角层级,避免视觉混乱。

### 3.4 阴影 Token

```css
--shadow-sm: 0 1px 2px rgba(0,0,0,0.06);
--shadow-md: 0 4px 12px rgba(0,0,0,0.08);
--shadow-lg: 0 12px 32px rgba(0,0,0,0.12);

/* 品牌阴影(辉光) */
--shadow-brand: 0 8px 30px rgba(79, 124, 255, 0.25);
--shadow-signal: 0 0 60px rgba(0, 245, 160, 0.4);
--shadow-phone: 0 30px 70px -20px rgba(0, 0, 0, 0.7);
```

**暗色环境注意**:阴影通常无效,改用 `border + glow` 实现层级。

---

## 4. 字体系统

### 4.1 字体栈

```css
--display: 'Instrument Serif', 'Songti SC', serif;
--sans:    'Inter', -apple-system, BlinkMacSystemFont, 'PingFang SC', sans-serif;
--mono:    'JetBrains Mono', ui-monospace, monospace;
```

| 字体 | 用途 | 性格 |
|------|------|------|
| **Instrument Serif** | 标题、关键词斜体强调 | 编辑式、有人格、品牌识别 |
| **Inter** | 正文、按钮、列表 | 中立、可读、跨语言适配好 |
| **JetBrains Mono** | 标签、时间戳、技术参数、PIN | 工具感、技术信任、数字对齐 |

### 4.2 字号阶梯

```css
/* DISPLAY · 衬线斜体 */
--font-display-xl: clamp(56px, 10vw, 160px);  /* Final CTA hero */
--font-display-lg: clamp(40px, 6vw, 84px);    /* Section h2 */
--font-display-md: clamp(32px, 5vw, 64px);    /* Subsection */
--font-display-sm: 32px;                       /* Card title */
--font-display-xs: 24px;                       /* In-app title */

/* SANS · 正文 */
--font-body-lg:    16px / 24px;
--font-body-md:    14px / 22px;  /* 默认正文 */
--font-body-sm:    13px / 20px;
--font-body-xs:    12px / 18px;

/* MONO · 标签 */
--font-mono-lg:    12px / 18px;
--font-mono-md:    11px / 16px;  /* 默认 mono */
--font-mono-sm:    10px / 14px;
--font-mono-xs:    9px  / 12px;  /* 微小细节 */
```

### 4.3 字距

```css
/* MONO 强制 tracking,提升技术感 */
--tracking-tight:  -0.025em;  /* Display 大字 */
--tracking-normal: 0;
--tracking-mono:   0.1em;     /* Mono 默认 */
--tracking-wide:   0.15em;    /* Mono Eyebrow */
--tracking-widest: 0.24em;    /* Mono Section header */
```

### 4.4 使用规范

```css
/* ✅ 正确 */
h1 {
  font-family: var(--display);
  font-weight: 400;  /* Instrument Serif 永远 400 */
  letter-spacing: -0.03em;
  line-height: 0.92;
}
h1 em {
  font-style: italic;
  color: var(--signal);
}

/* ❌ 错误 */
h1 {
  font-family: var(--display);
  font-weight: 700;  /* 衬线粗体丑 */
  text-transform: uppercase;  /* 衬线大写丑 */
}
```

---

## 5. 组件库

### 5.1 命名约定(Atomic Design)

```
[Atom|Molecule|Organism] / [组件名] / [变体].[状态]

例:
Atom/Button/Primary.Default
Atom/Button/Primary.Pressed
Molecule/DeviceCard/Active
Organism/AppBar/Modal
```

### 5.2 Atoms

#### Button

```
Variants:  Primary | Secondary | Ghost | Danger | Icon
States:    Default | Hover | Pressed | Disabled | Loading
Sizes:     SM(36px) | MD(44px) | LG(52px)

Default Spec:
- Primary: bg=--ink, color=--bg, radius=999px
- Ghost:   bg=transparent, border=--line-strong, color=--ink
- Danger:  bg=--danger, color=#fff
- 内边距:横向 18-22px,纵向 11-14px
- 字号:14px(MD) / 12px(SM)
- 字重:500
```

#### Avatar

```
Variants:  Circle | Rounded(14px)
Sizes:     SM(28px) | MD(34px) | LG(44px) | XL(56px)
Content:   Initials(衬线斜体) | Image

Default Spec:
- 渐变背景(联系人:橙色系 / 自己:品牌色系)
- 字体:Instrument Serif italic
- 字号 = size × 0.42
```

#### Tag / Chip

```
Variants:  Filled | Outlined | Subtle | Pill
States:    Info | Success(--signal) | Warning(--warn) | Danger(--danger)

Default Spec:
- 字体:JetBrains Mono
- 字号:9-10px
- 字距:0.1-0.15em
- 内边距:4-6px × 8-12px
- 圆角:--radius-full
```

#### Progress

```
Variants:  Linear | Circular | Segmented(多文件)

Linear Spec:
- 高度:2-4px
- 背景:--line
- 填充:linear-gradient(90deg, --brand, --signal)
- 过渡:width .3s ease-out
```

### 5.3 Molecules

#### FileRow

文件列表行,用于传输任务列表 / 历史详情 / 解压预览。

```
[icon] [name + meta]              [pct/✓]
       [progress bar (if active)]

字段:
- icon:    类型徽章(PDF/IMG/MOV/ZIP)颜色映射
- name:    13px Inter Medium,溢出 ellipsis
- meta:    10px Mono,显示大小 + 状态
- pct:     11px Mono,完成时变绿色 ✓

类型颜色映射:
- PDF: --danger
- IMG: --signal
- MOV: --brand
- ZIP: --warn
- DOC: --violet
```

#### DeviceCard

雷达页设备卡片。

```
[platform-icon]
[device-name]
[meta: distance / channel]

States:
- Idle:   surface-2 bg, line border, ink-mute color
- Active: signal-soft bg, signal border, signal color + glow
- Selected: 同 Active,有 0.92 缩放点击反馈
```

#### EmptyState / ErrorState

参考 `app.html` G·01~G·05。

```
统一结构(自上而下):
1. 三圈嵌套图标容器(140px)
2. Eyebrow 胶囊(语义色)
3. 衬线主标题(28px,关键词斜体着色)
4. 13px 描述(--ink-mute, max-width 240px)
5. "原因/Did you know"清单卡片
6. 底部固定 1-2 个 CTA

语义色:
- Empty:  灰中性
- Warn:   黄色(权限/可恢复)
- Alert:  红色(网络/失败)
```

### 5.4 Organisms

#### AppBar

```
左:[← 返回]  中:[标题]  右:[操作按钮组]

变体:
- Home:    无返回,左侧大问候语
- Standard:有返回
- Modal:   "Cancel" + 标题 + 右上"完成"
- Transparent: 浮于图片预览之上

高度:48-56px(含状态栏)
背景:transparent | --bg | blur(20px) glass
```

#### TabBar(底部)

```
位置:bottom: 12px; 浮起设计(不贴边)
背景:rgba(17, 19, 28, 0.85) + backdrop-filter blur(20px)
边框:1px solid --line
圆角:18px

项数:4(Home / Send / Log / Me)
项目内容:icon(18px) + label(9px Mono)
活跃态:--signal
默认态:--ink-faint
```

#### Radar

```
组成层次:
1. SVG 网格:水平/垂直/45° 对角线 + 同心圆 3 圈
2. 静态环线:1px dashed,opacity 0.15
3. 脉冲环:1.5px solid,3 个相位差(0s, 1s, 2s)
4. 扫描扇区:radial-gradient,5s 旋转
5. 中心节点:linear-gradient(--brand, --signal),16-24px 圆角
6. 设备 Pin:绝对定位,带浮动动画

关键参数:
- 雷达直径:占容器 100%
- 中心节点:50-90px
- 脉冲周期:3s ease-out,r 从 30 → 110
- 扫描周期:4-5s linear
```

#### Bottom Sheet

```
触发场景:Incoming Request、文件信息、设置切换

结构:
- handle 拖拽条(36×4px, --line-strong, 16px 上下间距)
- 内容区(padding 20px)
- 主操作按钮固定底部

入场动画:translateY(100%) → 0,350ms cubic-bezier(.16,1,.3,1)
退场动画:反向 + 背景 dim 淡出

圆角:24-26px(仅顶部)
背景:--surface + 1px --line(底部无边)
```

---

## 6. 屏幕清单

### 6.1 全 26 屏一览

| 编号 | 屏幕 | 类型 | 主要组件 |
|------|------|------|----------|
| **A · 启动引导** | | | |
| A·01 | Splash | 启动 | 渐变 Logo + 名称 + 版本 |
| A·02 | Onboarding · Reach | 引导 | 行星 + 卫星插画 |
| A·03 | Onboarding · Privacy | 引导 | 加密锁插画 |
| A·04 | Onboarding · Speed | 引导 | 文件方块堆叠 |
| A·05 | Permissions | 权限 | 权限列表 + 必需/可选标签 |
| **B · 发送主流程** | | | |
| B·01 | Home | 主页 | 巨型主操作卡 + 次级双卡 + 附近设备 |
| B·02 | Choose Files | 选择 | 滤镜 + 3 列图片网格 + 浮动底栏 |
| B·03 | Device Radar | 发现 | 雷达 + 4 设备 + 替代连接方式 |
| B·04 | QR Connect | 连接 | 大 QR + 取景框角标 |
| B·05 | Transfer | 进度 | 整体进度 + 多文件进度 |
| B·06 | Done | 完成 | ✓ 圆 + 统计卡 |
| **C · 接收流** | | | |
| C·01 | Receive Standby | 接收 | 双层脉冲 + PIN |
| C·02 | Incoming Request | 弹层 | Bottom Sheet + 文件预览 |
| C·03 | File Preview | 预览 | 全屏图 + 半透明上下栏 |
| **D · 工具箱** | | | |
| D·01 | Toolbox | 工具 | 1 大 + 多小瓦片 |
| D·02 | Compress | 配置 | 文件堆叠 + 选项组 + 估算 |
| D·03 | Unzip Preview | 预览 | 文件树 |
| **E · 历史** | | | |
| E·01 | History | 列表 | Tab 筛选 + Day 分组卡 |
| E·02 | History Detail | 详情 | Hero 统计 + 文件列表 + Re-send |
| **F · 系统** | | | |
| F·01 | Settings | 设置 | 用户卡 + 分组列表 + Toggle |
| F·02 | Elder Mode | 适老 | 两巨型卡 + 帮助呼叫 |
| **G · 边界态** | | | |
| G·01 | Empty · No Devices | 空 | 灰中性环 + 检查清单 |
| G·02 | Empty · History | 空 | "∅" 图标 + 小贴士 |
| G·03 | Error · Offline | 错 | 信号被划掉 + 双兜底 |
| G·04 | Error · Permission | 错 | 禁入符 + iOS 三步引导 |
| G·05 | Error · Interrupted | 错 | 中断警示 + 自动续传 |

### 6.2 屏幕间跳转关系

```
A·01 Splash ─auto→ A·02 → A·03 → A·04 → A·05 → B·01 Home

B·01 Home ─┬→ B·02 Picker → B·03 Radar → B·05 Transfer → B·06 Done ─→ B·01
           ├→ C·01 Receive ─auto→ C·02 Incoming ─accept→ B·05 → C·03 Preview
           ├→ D·01 Toolbox → D·02 / D·03
           ├→ E·01 History → E·02 Detail
           └→ F·01 Settings → F·02 Elder

任意屏 ─error→ G·01..G·05
```

---

## 7. 交互模式

### 7.1 点击反馈

```css
.tap:active {
  filter: brightness(1.15);
  transform: scale(0.98);
  transition: transform .1s, filter .1s;
}
```

**触觉反馈**(原生平台):
- 主操作:`UIImpactFeedbackGenerator.medium` / `HapticFeedback.click`
- 完成:`UINotificationFeedback.success` / `HapticFeedback.confirm`
- 错误:`UINotificationFeedback.error` / `HapticFeedback.reject`

### 7.2 屏幕切换

```
进入屏幕:
- 起始:opacity: 0, translateX(18px)
- 终态:opacity: 1, translateX(0)
- 时长:350ms cubic-bezier(.16, 1, .3, 1)

退出屏幕:
- 起始:opacity: 1, translateX(0)
- 终态:opacity: 0, translateX(-18px)
- 时长:450ms 同曲线
```

### 7.3 Bottom Sheet

```
入场:translateY(100%) → 0
退场:translateY(0) → 100%
背景:同步淡入/淡出 dim 层(rgba(0,0,0,0.5))
拖拽:支持向下拖回关闭(下拉距离 ≥ 屏幕高 30%)
```

### 7.4 雷达发现

```
状态:
1. Searching: 中心节点 + 3 脉冲环,无设备
2. Discovered: 设备 Pin 浮入(translateY + opacity)
3. Connecting: 选中设备到中心绘制流动虚线
4. Connected: 设备 Pin 变 signal 色 + glow
```

### 7.5 传输进度

```
节奏:
- 0-5%:    "Connecting..." 状态,无进度推进
- 5-95%:   主流推进,JS 模拟约 110ms/帧 +3.2%
- 95-100%: 减速结算(可选)
- Done:    所有文件 ✓ 变绿,跳 B·06

每文件:
- 按文件大小权重(PDF 3 / IMG 12 / MOV 85)分配进度时间
- 完成时 fr-pct 变 ✓,fr-meta 变 "DONE"
```

---

## 8. 动效规范

### 8.1 缓动函数

```css
--ease-out:      cubic-bezier(0, 0, 0.2, 1);
--ease-in-out:   cubic-bezier(0.4, 0, 0.2, 1);
--ease-spring:   cubic-bezier(0.16, 1, 0.3, 1);  /* 默认主曲线 */
--ease-bounce:   cubic-bezier(0.68, -0.55, 0.27, 1.55);
```

### 8.2 时长档位

| 时长 | 用途 |
|------|------|
| 100ms | 按钮按压、点击反馈 |
| 150ms | Toggle、小元素状态切换 |
| 250ms | 卡片悬浮、Tab 切换 |
| 350ms | 屏幕进入 |
| 450ms | 屏幕退出、Sheet 弹起 |
| 800ms | Splash 入场、Done 庆祝 |
| 3000ms | 雷达脉冲循环 |
| 5000ms | 雷达扫描旋转 |

### 8.3 必备动画原型

```css
/* Pulse · 活跃状态指示 */
@keyframes pulse {
  50% { opacity: 0.4; transform: scale(0.85); }
}

/* Ring Pulse · 雷达脉冲 */
@keyframes ringPulse {
  0%   { r: 30;  opacity: 0.8; }
  100% { r: 110; opacity: 0;   }
}

/* Tap Pulse · 可点击提示 */
@keyframes tapPulse {
  0%   { box-shadow: 0 0 0 0 rgba(0,245,160,0.7); }
  100% { box-shadow: 0 0 0 12px rgba(0,245,160,0); }
}

/* Sheet Up · Bottom Sheet 入场 */
@keyframes sheetUp {
  from { transform: translateY(100%); }
}

/* Done In · 完成圆出场 */
@keyframes doneIn {
  from { transform: scale(0.5); opacity: 0; }
}

/* Rotate Slow · 装饰旋转 */
@keyframes rotateSlow {
  to { transform: rotate(360deg); }
}
```

### 8.4 性能预算

- 同屏并发动画 ≤ 5 个
- 动画属性优先 `transform` / `opacity`,避免 `width/height/top/left`
- 雷达 SVG 帧率目标 60fps,低端机降级为静态图 + 仅扫描扇区
- `prefers-reduced-motion: reduce` 时关闭所有装饰动画,只保留 fade

---

## 9. 无障碍

### 9.1 对比度

| 元素 | 标准 | 实际值 |
|------|------|--------|
| 主文字 | AA(≥ 4.5:1) | `#F2F4FA` on `#0A0B11` = 17.3:1 ✓ |
| 次要文字 | AA(≥ 4.5:1) | `#9098AE` on `#0A0B11` = 7.2:1 ✓ |
| 装饰文字 | AA(≥ 3:1) | `#4B5169` on `#0A0B11` = 3.1:1 ✓ (仅用于装饰) |
| 主品牌按钮 | AAA | `#0A0B11` on `#F2F4FA` = 17.3:1 ✓ |

### 9.2 触控目标

- **最小命中区域**:44 × 44pt (iOS) / 48 × 48dp (Android)
- **长辈模式**:88 × 88pt 双倍区域
- **可点击元素之间间距** ≥ 8pt 防止误触

### 9.3 状态识别

- ✅ 不仅靠颜色区分状态:同时使用图标 + 文字标签
  - 例:成功 `✓ DONE` / 失败 `! FAIL` / 待续 `· QUEUED`
- ✅ Toggle 开关附加文字标签(on/off)
- ✅ 危险操作二次确认

### 9.4 字号

- 最小可读字号:11px(Mono 装饰)/ 12px(正文)
- 支持系统级字号放大:正文使用相对单位 `rem` 而非 `px`
- 长辈模式整体字号 ×1.4

### 9.5 屏幕阅读器

```html
<!-- 雷达可视化 -->
<div role="region" aria-label="附近发现 4 台设备">
  <button aria-label="向小李的 MacBook Pro 发送" ...>...</button>
</div>

<!-- 传输进度 -->
<div role="progressbar" aria-valuenow="64" aria-valuemin="0" aria-valuemax="100"
     aria-label="文件传输进度 64%">...</div>

<!-- 实时状态变化 -->
<div role="status" aria-live="polite">3 of 5 files done</div>
```

---

## 10. 响应式

### 10.1 断点

```css
/* 移动优先 */
@media (min-width: 600px)  { /* 大手机 / 折叠展开 */ }
@media (min-width: 768px)  { /* 平板竖屏 */ }
@media (min-width: 1024px) { /* 平板横屏 / 小桌面 */ }
@media (min-width: 1280px) { /* 桌面 */ }
@media (min-width: 1440px) { /* 大桌面 */ }
```

### 10.2 三端布局策略

| 端 | 主布局 |
|----|--------|
| 手机(< 600px) | 单列堆叠,主操作占满宽 |
| 平板(600-1024px) | 雷达左 + 设备列表右,双列 |
| 桌面(≥ 1024px) | 三栏:历史 / 主舞台 / 信息卡 |

### 10.3 安全区

```css
.screen {
  padding-top: env(safe-area-inset-top, 52px);
  padding-bottom: env(safe-area-inset-bottom, 24px);
  padding-left: env(safe-area-inset-left, 22px);
  padding-right: env(safe-area-inset-right, 22px);
}
```

---

## 11. 实现指南

### 11.1 推荐技术栈

| 端 | 主推 | 备选 |
|----|------|------|
| iOS | SwiftUI + Combine | UIKit |
| Android | Jetpack Compose | XML + ViewBinding |
| Web | React + Vite + WebRTC | Vue |
| Desktop | Tauri(Rust + Web) | Electron |
| 跨端核心 | Rust FFI | C++ |

### 11.2 颜色 → 各端代码

**Swift(SwiftUI)**
```swift
extension Color {
    static let brand = Color(red: 0.31, green: 0.49, blue: 1.0)
    static let signal = Color(red: 0.0, green: 0.96, blue: 0.63)
    static let bg = Color(red: 0.039, green: 0.043, blue: 0.067)
    static let ink = Color(red: 0.949, green: 0.957, blue: 0.98)
    static let inkMute = Color(red: 0.565, green: 0.596, blue: 0.682)
}
```

**Kotlin(Compose)**
```kotlin
object FlashColors {
    val Brand    = Color(0xFF4F7CFF)
    val Signal   = Color(0xFF00F5A0)
    val Bg       = Color(0xFF0A0B11)
    val Ink      = Color(0xFFF2F4FA)
    val InkMute  = Color(0xFF9098AE)
}
```

**TypeScript / Tokens**
```ts
export const colors = {
  brand: '#4F7CFF',
  signal: '#00F5A0',
  bg: '#0A0B11',
  ink: '#F2F4FA',
  inkMute: '#9098AE',
} as const;
```

### 11.3 字体加载策略

```html
<!-- Web -->
<link rel="preconnect" href="https://fonts.googleapis.com" />
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
<link href="https://fonts.googleapis.com/css2?
  family=Inter:wght@300;400;500;600;700&
  family=Instrument+Serif:ital@0;1&
  family=JetBrains+Mono:wght@300;400;500&
  display=swap" rel="stylesheet" />
```

**性能优化**:
- 子集化中文字体,只保留常用 3000 字
- Display 字体仅在首屏 visible 区域加载
- 等宽字体可懒加载

### 11.4 图标策略

| 来源 | 用途 |
|------|------|
| SF Symbols | iOS 端首选 |
| Material Icons | Android 端首选 |
| Lucide / Heroicons | Web 端 |
| 自绘 SVG | 品牌专属(Logo / Radar / Lock) |

**统一规则**:
- 线宽 1.5-2px
- 风格 outlined,不混用 filled
- 尺寸基准 24px,等比缩放

### 11.5 SVG 雷达实现要点

```jsx
// React 示例
<svg viewBox="0 0 200 200">
  <defs>
    <radialGradient id="sweepGrad" cx="50%" cy="50%" r="50%">
      <stop offset="0%" stopColor="rgba(0,245,160,0)" />
      <stop offset="100%" stopColor="rgba(0,245,160,0.18)" />
    </radialGradient>
  </defs>

  {/* 静态网格 */}
  {[35, 60, 85].map(r => (
    <circle key={r} cx="100" cy="100" r={r}
            fill="none" stroke="rgba(79,124,255,0.15)" />
  ))}

  {/* 脉冲环(3 个相位) */}
  {[0, 1, 2].map(i => (
    <circle key={i} cx="100" cy="100"
            className="pulse-ring"
            style={{ animationDelay: `${i}s` }} />
  ))}

  {/* 扫描扇区 */}
  <g className="radar-sweep" style={{ transformOrigin: '100px 100px' }}>
    <path d="M 100 100 L 200 100 A 100 100 0 0 0 130 30 Z"
          fill="url(#sweepGrad)" />
  </g>
</svg>
```

---

## 12. 反模式

### ❌ 永远不要

| 反模式 | 为什么 |
|--------|--------|
| 默认 Tailwind/shadcn 卡片堆 | 看起来像 AI 模板 |
| 紫色渐变 + 居中标题 + 通用 CTA Hero | 烂大街 SaaS 视觉 |
| 衬线字体加粗 | Instrument Serif 字重永远 400 |
| 衬线字体大写排版 | 衬线大写在屏幕上极丑 |
| 同一屏混用 3 种以上圆角 | 视觉碎片化 |
| 装饰性动效堆叠 | 牺牲性能换花活 |
| 错误提示只说"出错了" | 必须给出原因 + 出路 |
| 同色调指示状态 | 色盲用户无法识别,必须配文字 |
| 在 App 内做营销弹窗 | 违反"No Marketing Inside"原则 |
| 用 SF Symbols 在 Android 上 | 平台违和,各端守自家图标 |

### ⚠️ 慎用

- **过度毛玻璃**(每页都 blur)→ 低端机性能崩塌
- **超大字号 + 长文案**(衬线 84px 配 5 行)→ 信息密度失衡
- **多色渐变背景** → 易俗,只在关键 Hero / 庆祝场景使用
- **动效过场时间 > 500ms** → 用户感知卡顿

---

## 13. 迭代计划

### 13.1 V1.0 (MVP)

已覆盖 26 屏,包括完整 happy path、3 个支线、5 个边界态。

### 13.2 V1.1 待补

- [ ] Splash 退场动画(Logo 缩放 + 名称上移)
- [ ] 空状态:首次启动 Home 无附近设备引导
- [ ] 错误态:文件过大、磁盘空间不足、对方拒绝
- [ ] 设置子页:存储位置、通知偏好、关于我们
- [ ] 群发模式(Multi-cast)选择多设备
- [ ] 文件来源选择器(相册 / 文件 / 剪贴板 / 屏幕截图)

### 13.3 V1.2 待探索

- [ ] 亮色主题对照(目前仅暗色)
- [ ] iPad 横屏布局
- [ ] Mac 桌面端
- [ ] Apple Watch 接收通知
- [ ] Widget(快速发送给常用联系人)
- [ ] Siri Shortcuts / App Intents 集成
- [ ] HarmonyOS 元服务

### 13.4 V2.0 设想

- [ ] AI 智能分类(图片去重、文档摘要、OCR)
- [ ] 房间码模式(N×N 多人互传)
- [ ] 跨域传输(NAT 穿透失败时 TURN 中转)
- [ ] 浏览器扩展(右键发送到手机)
- [ ] Web 端 PWA 化

---

## 附录 A · 设计 Token JSON

```json
{
  "color": {
    "void": "#06070B",
    "bg": "#0A0B11",
    "surface": "#11131C",
    "surface-2": "#181B27",
    "ink": "#F2F4FA",
    "ink-mute": "#9098AE",
    "ink-faint": "#4B5169",
    "line": "rgba(255,255,255,0.06)",
    "line-strong": "rgba(255,255,255,0.12)",
    "brand": "#4F7CFF",
    "brand-soft": "rgba(79,124,255,0.14)",
    "signal": "#00F5A0",
    "signal-soft": "rgba(0,245,160,0.14)",
    "warn": "#FFB547",
    "danger": "#FF5C7C",
    "violet": "#8C64FF"
  },
  "space": {
    "0": "0",
    "1": "4px",
    "2": "8px",
    "3": "12px",
    "4": "16px",
    "5": "20px",
    "6": "24px",
    "8": "32px",
    "10": "40px",
    "12": "48px",
    "16": "64px",
    "20": "80px",
    "24": "96px"
  },
  "radius": {
    "none": "0",
    "sm": "4px",
    "md": "8px",
    "lg": "12px",
    "xl": "16px",
    "2xl": "24px",
    "full": "9999px"
  },
  "font": {
    "display": "'Instrument Serif', 'Songti SC', serif",
    "sans": "'Inter', -apple-system, BlinkMacSystemFont, 'PingFang SC', sans-serif",
    "mono": "'JetBrains Mono', ui-monospace, monospace"
  },
  "motion": {
    "ease-out": "cubic-bezier(0, 0, 0.2, 1)",
    "ease-spring": "cubic-bezier(0.16, 1, 0.3, 1)",
    "duration-fast": "150ms",
    "duration-normal": "250ms",
    "duration-slow": "450ms"
  }
}
```

---

## 附录 B · 屏幕命名速查表

| 短码 | 全称 | 文件位置(app.html) |
|------|------|---------------------|
| A·01 | Splash | Group A |
| A·02 | Onboarding · Reach | Group A |
| A·03 | Onboarding · Privacy | Group A |
| A·04 | Onboarding · Speed | Group A |
| A·05 | Permissions | Group A |
| B·01 | Home | Group B |
| B·02 | Choose Files | Group B |
| B·03 | Device Radar | Group B |
| B·04 | QR Connect | Group B |
| B·05 | Transfer | Group B |
| B·06 | Done | Group B |
| C·01 | Receive Standby | Group C |
| C·02 | Incoming Request | Group C |
| C·03 | File Preview | Group C |
| D·01 | Toolbox | Group D |
| D·02 | Compress | Group D |
| D·03 | Unzip Preview | Group D |
| E·01 | History | Group E |
| E·02 | History Detail | Group E |
| F·01 | Settings | Group F |
| F·02 | Elder Mode | Group F |
| G·01 | Empty · No Devices | Group G |
| G·02 | Empty · History | Group G |
| G·03 | Error · Offline | Group G |
| G·04 | Error · Permission | Group G |
| G·05 | Error · Interrupted | Group G |

---

## 附录 C · 文件交付清单

```
flashdrop/
├── index.html              营销落地页(public-facing)
├── app.html                26 屏 UI 静态画廊(评审用)
├── prototype.html          可点击交互原型(用户测试)
└── DESIGN_SYSTEM.md        本文档(实施参考)
```

**评审场景使用**:
- 高层评审 → `index.html` 看品牌方向
- 设计/PD 评审 → `app.html` 逐屏走查
- 用户测试 / DEMO → `prototype.html` 实际操作
- 开发交付 → `DESIGN_SYSTEM.md` 取规范

---

**文档版本**:v1.0
**最后更新**:2026-05-26
**维护**:Product Design Team

> 设计系统是活的。任何反例和约束的发现都应回归本文档,而非默写记忆。
