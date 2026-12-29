# 图标与配色 · v0.5.1

这套视觉语言在 **v0.5.1** 已落地（实体 MX5 / Android 5.1 / Flyme 6.3.5.0A）。图标与配色不需要依赖外部设计工具或字体。

## A · 心芽

![心芽与配色预览](icon-a-board.png)

- **主图形**：两片奶油色的叶片合成一颗心；中间留出芽缝，右上角是一枚暖色小点。
- **寓意**：照护（心）× 成长（叶）× 记录（点）；不画奶瓶、宝宝脸或医疗符号，覆盖吃奶、尿布、睡眠与成长全部场景。
- **底色**：松绿 `#2E6658`；叶片奶油 `#F5EBDD`；暖点 `#D3A35F`。
- **规格**：48–192px 五档启动图标，纯平面色块，无渐变、无阴影、无小字；图形在安全区内，四角透明，兼容圆角/圆形裁切。
- **源文件**：[512px 主 SVG](ic-sprout-a.svg)、[512px PNG](ic-sprout-a-512.png)、[192](ic-sprout-a-192.png) / [144](ic-sprout-a-144.png) / [96](ic-sprout-a-96.png) / [72](ic-sprout-a-72.png) / [48](ic-sprout-a-48.png)。
- **生成**：`python3 tools/generate_icons.py` 只使用标准库，用 4× 超采样重绘五档 `mipmap-*/ic_launcher.png`。设计板可在 macOS 上用 `sips -s format png icon-a-board.svg --out icon-a-board.png` 重新导出。

### 界面线性图标

今天页的月亮/太阳、更多、前后日期，以及统计/成长/设置的返回按钮都改为 24dp 单色 VectorDrawable（48dp 点击热区），不再使用 `☾ ☀ ⋯ ‹ ›` 字体字符。

| 图标 | 资源 |
| --- | --- |
| 月亮（日间时显示“切到夜间”） | `ic_moon.xml` |
| 太阳（夜间时显示“切到日间”） | `ic_sun.xml` |
| 更多（横排三个圆点） | `ic_more.xml` |
| 前后日期 / 返回 | `ic_chevron_left.xml`、`ic_chevron_right.xml` |

底部三个大动作仍保留纯文字，不另加图标；三条活动只保留 9dp 分类色点，避免界面重新变挤。

## 配色

日间保留暖纸底，文字与分隔线由暖棕收为松绿中性色；夜间保留纯黑与暖色文字。色彩语义固定：

- 松绿：只表示可操作 / 已选中；
- 三组活动色：吃奶 / 尿布 / 睡眠，只用于色点、类别标识；
- 陶橘：只表示当前“醒了”状态；
- 红：只用于删除、错误等危险操作；
- 小吃奶棕、湖青尿布、靛蓝睡眠；小便和大便共用同一组尿布湖青，不再单独保留棕色 `stoolAccent`。

| Token | 日间 | 夜间 | 用途 |
| --- | --- | --- | --- |
| pageBg | `#F4F0E8` | `#000000` | 页面背景 |
| cardBg | `#FFFDF8` | `#12110F` | 活动卡、弹层 |
| textPrimary | `#202824` | `#E2D4BE` | 标题、关键数字 |
| textSecondary | `#5C6861` | `#AA9A83` | 说明、时间、相对时间 |
| textHint | `#8B948D` | `#817566` | 占位提示 |
| divider | `#DDE3DC` | `#2A2C25` | 卡片内分隔、列表细线 |
| brand | `#2E6658` | `#D3A35F` | 选中筛选、链接、操作 |
| onBrand | `#FFFFFF` | `#1B130A` | 品牌色上的文字/图标 |
| accentSoft | `#DDEBE4` | `#281F14` | 进行中高亮、轻提示 |
| buttonBg | `#EAE3D4` | `#1D1A15` | 底部动作按钮底色 |
| buttonText | `#26312C` | `#D8C9B4` | 底部动作按钮文字 |
| feedAccent | `#92551D` | `#D9AD72` | 吃奶 |
| urineAccent | `#2A7374` | `#83B8B1` | 小便 |
| stoolAccent | `#2A7374` | `#83B8B1` | 大便（与尿布共用湖青） |
| sleepAccent | `#56538E` | `#A9A2D8` | 睡眠 |
| wakeBg | `#A9502B` | `#B98250` | “醒了”/醒来状态 |
| danger | `#A43A31` | `#E38F84` | 删除、错误 |

按 WCAG 2.x 计算的关键组合对比度（本机脚本核算）：

| 组合 | 日间 | 夜间 |
| --- | --- | --- |
| 主文字 / 卡片 | 14.9:1 | 12.9:1 |
| 次文字 / 卡片 | 5.7:1 | 6.9:1 |
| 品牌 / 卡片 | 6.5:1 | 8.2:1 |
| 吃奶 / 尿布 / 睡眠色点或文字 | 5.8 / 5.4 / 6.8:1 | 9.1 / 8.5 / 7.9:1 |
| 白色文字 / 醒来按钮底 | 5.4:1 | — |

提示文字 `textHint` 的对比度约 3.1:1（日间），只用于输入框占位，不承载关键信息。

## 实机截图

- [今天页 · 日间](../device-screenshots/today-v051-day.png)
- [今天页 · 夜间](../device-screenshots/today-v051-night.png)
- [统计页顶栏](../device-screenshots/stats-v051-top.png) · [成长页顶栏](../device-screenshots/growth-v051-top.png) · [设置页顶栏](../device-screenshots/settings-v051-top.png)
