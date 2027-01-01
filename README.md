# 晨晨日记

面向 **魅族 MX5（Android 5.1 / API 22 / Flyme 6.3.5.0A）** 的离线婴儿护理日志。使用原生 Java + XML View，没有运行时第三方依赖、没有账号、没有联网权限。

当前交付版本：**v0.7.4**。安装包在 [dist/babycare-v0.7.4.apk](dist/babycare-v0.7.4.apk)。

GitHub Release：[v0.7.4](https://github.com/historyliao/babycare/releases/tag/v0.7.4) · [发布说明（含针对的系统版本）](docs/RELEASES/v0.7.4.md)。上一版：[v0.6.0](https://github.com/historyliao/babycare/releases/tag/v0.6.0)。

> 已在 **实体 MX5 / Android 5.1 / Flyme 6.3.5.0A** 上安装并完成核心流程验收，包括三类记录、Flyme 时间选择器、夜间模式、文件选择器导出、清空后的备份恢复，以及强杀应用后的数据与进行中睡眠保留。另有 Android 5.1.1 模拟器上的跨午夜样本和删改回归。详见[验证记录](docs/VERIFICATION.md)。

v0.2.0 新增**大便颜色**：可选黄色、绿色、棕色、黑色、红色、灰白色、其他或未记录。颜色在录入、编辑、时间线、今日汇总、统计分布、备份中完整支持，并兼容 v0.1.x 的备份格式与数据库。

v0.3.0 新增**列表筛选**：今日时间线与统计页明细均可在“全部 / 吃奶 / 大小便 / 睡眠”四列间切换。“全部”是每次启动的默认选项，按时间倒序展示；“大小便”同时包含小便、大便及混合尿布。筛选只作用于下方列表，不改变上方全天汇总、底部分类记录或进行中的睡眠提示。

v0.4.0 做了产品体验重排，并新增**身高体重记录**：今天页改为单行紧凑汇总 + “上次吃奶 / 上次尿布 / 当前睡眠”最近条；四列筛选固定在底部并显示条数，筛选后只筛列表；顶栏夜间模式一键切换；点汇总或最近条进入统计时自动带上对应筛选；摘要文案统一为更易读的“未记录 / 少 1 · 中 2”，触控目标不小于 48dp。成长页可记录、编辑、删除身高（cm，1 位小数）和体重（kg，2 位小数），可只填一项；与日常时间线分开，不占四列护理筛选。备份升级为 `schemaVersion: 3` 并兼容 v1/v2；设置页显示上次备份时间，今天页在 7 天未备份时给可“稍后 3 天”的低频提醒。

v0.4.1 将**体重的输入、编辑和显示单位统一为斤**（1 斤 = 500 克），最多 2 位小数，例如录入 `8.5` 显示为“体重 8.5 斤”。内部仍按克保存，所以数据库、备份 `schemaVersion: 3` 与旧成长数值完全兼容，不需要迁移；已有以克存储的数据会自动换算显示。

v0.5.0 参考 Huckleberry 的“按活动看最近一次”、PiyoLog 的紧凑时间流和只保留必要入口，重排了**今天页**：原来的四列汇总和三项“最近”合并成一张三行“今日活动”卡（每行同时给今天的累计和最近一次事实）；筛选移到“当天记录”标题右侧，去掉命中数字和常驻范围说明；时间线改成连续轻量列表 + 细分隔线，不再一条一张卡片；顶栏只留夜间切换和“更多”（统计、成长、设置）；备份提醒不再占用主界面，状态留在设置页。切换日期/主题时会保留当前筛选和所选日期（历史日期显示“当日活动”，不混入实时“上次”状态）。

v0.5.1 更新**图标与配色**：启动图标改为“心芽”（两片叶合成心形，右上暖点代表一天一条记录）；今天页的月亮/太阳、更多、前后日期以及统计/成长/设置的返回箭头全部换成自绘单色 VectorDrawable，不再依赖 Unicode 字形或彩色 Emoji。日间保留暖纸底，文字、分隔线和辅助色收成松绿中性系；夜间保留纯黑与暖色文字。活动色收敛为吃奶 / 尿布 / 睡眠三组，`stoolAccent` 与尿布共用湖青色。设计板与图标源稿保存在 [docs/design/](docs/design/)。

v0.6.0 统一了**统计页和设置页**：统计页从四张大卡片改为一张三行可展开概览（吃奶 / 尿布 / 睡眠），默认只显示当天累计；点行展开方式、量级、颜色、跨夜等细节。明细筛选移到“本日明细”标题行并去掉命中数字，只筛选下方列表。设置页把“数据与备份”放到最前，“外观”精简为一行开关，“统计口径”和“关于”各成为独立二级页面；设置首屏不再被长说明占满。

v0.7.0 新增按内容命名的**日常记录**入口（更多 → 日常记录）：每日时间条把睡眠画成连续时间条、吃奶与尿布按时刻标点；每周/每月柱状图按真实自然日对齐，可切换睡眠、吃奶次数、已记录奶量、小便次数、大便次数，支持上一段/下一段、点柱查看当天并进入明细。**身高体重**页顶部新增身高 cm / 体重斤的自身记录折线，点数据点显示数值；没有 WHO 参考线、评分或医疗判断。本版不需要新表或新备份字段。

v0.7.1 尝试将入口改为“日常记录 / 身高体重”。

v0.7.2 按最终决定把两个入口合并回 **趋势**：“更多”菜单仅保留 **统计 / 趋势 / 设置**；进入“趋势”后，顶部四个内容分类为 **睡眠 / 吃奶 / 大小便 / 身高体重**。身高体重不再是“更多”的独立入口，而是在趋势页内拥有自己的高度曲线、测量列表、新增与编辑；原 `GrowthActivity` 与独立标题页已移除。睡眠、吃奶、大小便继续保留每日 / 每周 / 每月与各自的指标；数据与 schema 不变。

v0.7.3 尝试用长箭头与细尖括号区分返回和日期翻页。

v0.7.4 改为 **物理返回键 + 独立翻页触控**：页面内不再显示返回箭头，统计、趋势、设置、统计口径/关于的返回统一使用 Android 系统物理返回键（按返回手势或返回键退出页面）；左右翻页改成独立的圆角按钮（48dp 热区，视觉与文字标签分离），到达“今天”或最后一页时方向键置灰不可点。趋势页的分类、周期和指标按钮都使用圆角样式，误触不会再返回或误翻。

## 界面

v0.5.1 今天页（实体 MX5，原始数据与验收临时数据见验证记录）：

| 日间：新配色 + 矢量图标 | 夜间：纯黑 + 暖色 |
| --- | --- |
| ![日间](docs/device-screenshots/today-v051-day.png) | ![夜间](docs/device-screenshots/today-v051-night.png) |

图标设计板：[心芽与配色预览](docs/design/icon-a-board.png) · [主 SVG](docs/design/ic-sprout-a.svg) · [512px PNG](docs/design/ic-sprout-a-512.png) · 多尺寸 PNG 在 [docs/design/](docs/design/)。系统图标验证：[统计](docs/device-screenshots/stats-v051-top.png) · [成长](docs/device-screenshots/growth-v051-top.png) · [设置](docs/device-screenshots/settings-v051-top.png)。

**v0.6.0 统计与设置**（实体 MX5）：

| 当日统计：三行折叠概览 + 内联筛选 | 三行全部展开 | 吃奶筛选空态 |
| --- | --- | --- |
| ![统计默认](docs/device-screenshots/stats-v060-default.png) | ![统计展开](docs/device-screenshots/stats-v060-expanded.png) | ![统计筛选](docs/device-screenshots/stats-v060-filter-feeding.png) |

[设置页：数据与备份置顶](docs/device-screenshots/settings-v060-top.png) · [统计口径二级页](docs/device-screenshots/info-v060-rules.png) · [关于二级页](docs/device-screenshots/info-v060-about.png)

**v0.7.2 趋势四分类**（实体 MX5）：

| 趋势：睡眠分类 | 趋势：身高体重分类 |
| --- | --- |
| ![趋势睡眠](docs/device-screenshots/trends-v072-sleep.png) | ![趋势身高体重](docs/device-screenshots/trends-v072-growth.png) |

**v0.7.3 返回与翻页区分**（实体 MX5）：[统计页（返回长箭头 vs 日期尖括号）](docs/device-screenshots/nav-v073-stats.png) · [趋势页](docs/device-screenshots/nav-v073-trends.png) · [设置页](docs/device-screenshots/nav-v073-settings.png) · [今天页日间](docs/device-screenshots/nav-v073-today.png) · [夜间](docs/device-screenshots/nav-v073-night.png)

**v0.7.4 物理返回 + 独立触控按钮**（实体 MX5）：[今天页](docs/device-screenshots/nav-v074-today.png) · [统计页](docs/device-screenshots/nav-v074-stats.png) · [趋势页](docs/device-screenshots/nav-v074-trends.png)

v0.7.0 旧版单分类图表（保留作历史对照）：

| 每周睡眠柱图 | 每日时间条 | 身高曲线 | 体重曲线 |
| --- | --- | --- | --- |
| ![每周睡眠](docs/device-screenshots/trends-v070-week-sleep.png) | ![每日时间条](docs/device-screenshots/trends-v070-day.png) | ![身高曲线](docs/device-screenshots/growth-v070-height.png) | ![体重曲线](docs/device-screenshots/growth-v070-weight.png) |

更多：[每周小便次数](docs/device-screenshots/trends-v070-week-urine.png) · [每月空视图](docs/device-screenshots/trends-v070-month.png) · [身高体重空状态](docs/device-screenshots/growth-v070-empty.png)

v0.5.0 旧配色版的今天页（保留作对照）：[今天页重排](docs/device-screenshots/today-v050.png) · [筛选空态](docs/device-screenshots/today-v050-filter-empty.png) · [历史日期](docs/device-screenshots/today-v050-history.png) · [夜间历史](docs/device-screenshots/today-v050-night-history.png) · [更多菜单](docs/device-screenshots/today-v050-more-menu.png) · [进行中睡眠（已撤销）](docs/device-screenshots/today-v050-ongoing.png)

v0.4.x 界面与成长：

成长与备份（实体 MX5，v0.4.1）：[成长空状态](docs/device-screenshots/growth-v041-empty.png) · [记录身高体重表单](docs/device-screenshots/growth-v041-form.png) · [体重 8.5 斤的填写状态（验收时临时数据）](docs/device-screenshots/growth-v041-filled.png) · [保存后的成长记录](docs/device-screenshots/growth-v041-list.png) · [设置中的数据与备份](docs/device-screenshots/settings-v040-backup.png) · [空筛选状态](docs/device-screenshots/today-v040-diaper-empty.png)

更早的[模拟器截图](docs/screenshots/)与[实体 MX5 截图](docs/device-screenshots/)保留为 v0.1–v0.3 的验收记录。

大便颜色界面（实体 MX5）：[尿布表单与已选颜色](docs/device-screenshots/diaper-color-yellow.png) · [颜色选择器](docs/device-screenshots/stool-color-picker.png) · [夜间选择器](docs/device-screenshots/stool-color-picker-night.png) · [当日颜色统计](docs/device-screenshots/stats-stool-colors.png) · [今日汇总与时间线](docs/device-screenshots/today-stool-colors.png)

四列筛选界面（实体 MX5）：[全部](docs/device-screenshots/filter-all.png) · [吃奶](docs/device-screenshots/filter-feeding.png) · [大小便（验收时临时录入）](docs/device-screenshots/filter-diaper.png) · [睡眠](docs/device-screenshots/filter-sleep.png) · [统计明细中的吃奶筛选](docs/device-screenshots/filter-stats-feeding.png)

## 已实现

- **吃奶**：亲喂 / 瓶喂；发生时间默认现在；可选奶量（1–2000 ml）和时长（1–1440 分钟）；常用奶量快捷项和上次用量。亲喂不要求填毫升，空奶量一直显示为“未计量”，不会当 0。
- **尿布**：一次记录可同时包含小便和大便，各选少 / 中 / 多 / 未记录；两类分别计数，一条混合尿布在两类中各计一次。大便还可选填颜色：黄色、绿色、棕色、黑色、红色、灰白色、其他或未记录；选择项带固定色点，颜色不是必填项，未填时始终明确显示“颜色未记录”。
- **睡眠**：今天没有进行中睡眠时，点“睡觉”直接开始；点“醒了”结束；8 秒内可撤销。可补录任意已结束的睡眠，可修正起止时间或重新标记为仍在睡。睡眠区间不得重叠，最多一段进行中。进行中的睡眠现在是时间线里一条高亮记录，也计入“全部”和“睡眠”的筛选条数。
- **查看与修正**：任意历史日期、日期选择和“回到今天”；时间线点任一条即可修改或确认删除；编辑后汇总立即重算。
- **今日活动**：顶部一张三行卡片，每行是吃奶 / 尿布 / 睡眠。右侧显示今天的累计（如“今天 1 次 · 已记 60 ml”“今天 小便 0 · 大便 0”），下方显示最近一次事实（相对时间、方式与奶量 / 尿布摘要 / 正在睡或醒着多久）。点任一行进入对应筛选的统计明细。翻到历史日期时标题变“当日活动”，只显示当天累计，不把实时“上次”混进来。
- **当日统计**：上方是一张三行概览卡：吃奶、尿布（合并小便与大便）、睡眠，默认只显示一行总数；点任一行展开量级、颜色、方式和跨夜等计算细节，再点收起。下方“本日明细”与今天页同样是内联四列筛选，只筛明细；顶部统计入口进“全部”，从今天活动行进入带对应筛选。
- **列表筛选与时间线**：“当天记录”标题右侧是紧凑的 全部 / 吃奶 / 大小便 / 睡眠 四列筛选，不显示命中数；选中某类后才出现一行“仅显示吃奶”这样的轻提示。默认“全部”、按发生时间倒序，筛选只影响下方列表、不改上方全天汇总；无命中时显示“没有吃奶记录 / 点「全部」查看其他记录”。时间线是连续轻量列表：左侧日期与一条细时间轴轨道，记录之间薄分隔线，不再每条一块大卡片。重新启动默认回到“全部”，夜间切换或系统重建会保留当前筛选和所选日期。
- **顶栏与入口**：今天页只留标题、日/夜切换和“更多”按钮；“更多”里是 **统计 / 趋势 / 设置**。趋势页内部的 **睡眠 / 吃奶 / 大小便 / 身高体重** 是内容分类而不是顶层菜单。点活动卡三行分别带筛选进入当天统计；顶部统计入口进“全部”。备份提醒不再出现在今天页，设置页继续显示“上次备份：今天 HH:mm / 尚未导出过备份”与导出入口。
- **图标与配色**：启动图标为“心芽”（松绿底、两片奶油色叶合成心形、右上暖点）；心形与叶脉在 48–192px 五档均有输出。顶栏月亮/太阳、更多、前后日期和二级页返回键都是 24dp 单色矢量线稿（48dp 热区）。颜色语义：松绿只表示操作/已选中，吃奶棕、尿布湖青、睡眠靛蓝只表示记录类型，陶橘只用于“醒了”，红色只用于危险操作；具体色值与对比度见 [docs/design/README.md](docs/design/README.md)。
- **跨午夜**：按本地自然日 00:00–24:00 切片计算睡眠。22:00–07:00 会拆成当天 2 小时 + 次日 7 小时，合计不重不漏；进行中的睡眠计入已睡时间并标“进行中”。
- **趋势（v0.7.2）**：从“更多 → 趋势”进入，顶部固定四分类：**睡眠、吃奶、大小便、身高体重**。睡眠和吃奶不得借用同页旧配色点；四个分类按钮为 48dp，选中项品牌色。“睡眠”保留每日时间条（靛蓝条）与每周/每月总睡眠时长柱图；“吃奶”有吃奶次数 / 奶量 ml 两个指标；“大小便”有小便次数 / 大便次数；“身高体重”有变化曲线（身高 cm / 体重斤）、自己的测量记录列表与记身高体重按钮，可点记录编辑、删除。
- **身高体重（在趋势内）**：进入方式为“更多 → 趋势 → 身高体重”。一次测量可只记身高、只记体重或两者都记（至少一项）。身高显示为 cm（内部毫米，最多 1 位小数），体重显示为斤（内部克，1 斤 = 500 克，最多 2 位小数，例如“体重 8.5 斤”）；折线只显示自己的测量记录，不显示 WHO 参考线、百分位或正常/异常判断，也不混入当天喂养时间线。
- **夜间模式**：今天页顶栏的月亮/太阳按钮一步切换，设置页开关仍可用；纯黑背景、暖色文字，状态保存在本机。切换引起页面重建时保留当前筛选和所选日期（历史日期不会跳回今天）。
- **设置信息架构**：**数据与备份**置顶（上次备份时间、本机各类记录数、导出完整备份、从备份恢复与 Flyme 文件选择器提示）；**外观**只留夜间模式开关；**统计口径**与**关于**（版本、目标设备、隐私说明）各是一个独立二级页。
- **离线备份**：通过系统文件选择器导出带版本号的完整 JSON（当前 `schemaVersion: 3`，含 `growth`；v2 的 `stoolColor` 与 v1/v2 备份均可导入）。恢复前校验格式、版本、字段、ID、时间、颜色、成长数值及睡眠重叠，并先自动保存恢复前副本（位于应用专属外部目录 `Android/data/com.babycare.app/files/backups/`，不可用时退到内部目录）。设置页显示最近一次导出时间与身高体重条数；v0.5.0 起主界面不再显示备份提醒卡。
- **隐私**：清单中没有 `uses-permission`；`allowBackup=false`；不包含联网、统计或广告代码。卸载前请先导出备份。

## 安装到 MX5

1. 把 [APK](dist/babycare-v0.7.4.apk) 拷贝到手机存储，用文件管理器点开并允许本次安装；或打开 USB 调试后用电脑执行：

   ```bash
   adb install -r babycare-v0.7.4.apk
   ```

   如果电脑安装返回 `INSTALL_FAILED_USER_RESTRICTED`，这是 Flyme 的额外限制：进入 **手机管家 → 权限管理 → USB 安装管理**，把“晨晨日记”从“询问”改为“允许”即可。总开关可以保持开启；安装后如需收紧权限，可改回“询问”。
2. 首次启动直接进入“今天”，不需要账号、联网或权限确认。
3. 以后升级请**覆盖安装，不要先卸载**，并保留本地的 `keystore/` 与 `keystore.properties`。卸载或清除应用数据会删除全部日志。
4. **Flyme 文件选择器提示**：导出时如果只看到“最近”，点顶部菜单 →“显示内部存储设备”，选择内部存储空间后保存；恢复时在内部存储空间点搜索，输入 `晨晨日记备份` 即可找到新导出的备份（旧版 `babycare-backup-*.json` 备份仍可选择恢复）。应用设置页的“数据与备份”区域也有这条提醒。

APK SHA-256（也见 [SHA256SUMS.txt](dist/SHA256SUMS.txt)）：

```text
e52d537cb46ef675154c67dbc84558ba9aa707f30e682156276fa0b6faf589f5  babycare-v0.7.4.apk
```

## 日统计口径

| 指标 | 规则 |
| --- | --- |
| 吃奶次数 | 当天所有吃奶记录，亲喂和瓶喂都计 |
| 已记录奶量 | 只累加明确填写的 ml；未填写的次数单列，不当作 0 |
| 小便 / 大便 | 分别统计“有”的记录条数，以及少 / 中 / 多 / 未记录量的分布；量级不能相加成容量。大便另按颜色分别计数，颜色与量级各自独立，不重复计入次数 |
| 睡眠 | 每段区间与当天 `[00:00, 次日 00:00)` 的重叠部分之和；今天最多计算到当前时刻 |

“一天”固定按查看时的设备本地时区解释，不设自定义日起点。修改设备时区后，绝对时刻不变，但记录可能归入另一个本地日期。所有合计都在打开页面时由原始记录派生，不存快照。

## 构建与测试

需要 JDK 17 和 Android SDK（Platform 35，AGP 会自动安装所需 Build-Tools）。可用 Android Studio 打开，或：

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

- `minSdk 22` / `targetSdk 28` / `compileSdk 35`，源代码与产物均为 Java 8 兼容。
- 没有 AndroidX、Compose、Room、WebView、Flutter 或运行时第三方依赖，也没有第三方图表库；安装包约 150 KB。
- 签名：APK 同时带 v1 与 v2 签名，证书 SHA-256 为 `3d2ff627fbb1f33ee1b73af24feb4fe63dd7a279db3f770ee7941b412c3b538c`。发布密钥仅用于本地安装，相关文件已加入 `.gitignore`。
- 若缺少 `keystore.properties`，`assembleRelease` 仍可生成未签名包；要产出可覆盖升级的签名包需保留并传入原密钥。
- 本机临时工具链位于已忽略的 `.toolchain/`；`local.properties` 和它都是机器相关文件。

自动检查结果：**56 个 JVM 单元测试全部通过，Lint 0 errors**；没有 API 级别兼容性告警。146 条 warning 属于中文界面硬编码、旧系统不要求 RTL、竖屏锁定等提示。数据库与备份 schema 仍为 3；v0.7.4 只改导航交互与触控区域，不改数据格式与功能。v0.7.4 已在 MX5 上从 v0.7.3 覆盖安装验证并保留设备原有记录（详见验证记录）。完整的手工验证与剩余边界见 [docs/VERIFICATION.md](docs/VERIFICATION.md)。

## 项目结构

```text
app/src/main/java/com/babycare/app/
  core/        Async、SharedPreferences
  model/       吃奶、尿布、睡眠、身高体重记录
  domain/      时间、日汇总、时间线、筛选、成长单位、备份编解码、备份提醒策略
  data/        SQLite schema 与唯一写入口 CareRepository
  ui/          Activity、表单 Dialog、适配器和主题（含 Today、Stats、Growth、Settings）
app/src/test/  无 Android 依赖的规则与备份格式测试
docs/          截图、验证记录和调试架构图
dist/          已签名 APK 与 SHA-256
tools/         图标生成脚本
```

## 范围

首版只有一个宝宝、单机、本地数据。暂不包含七日趋势、CSV、提醒、云同步、多设备或任何医疗建议。大便颜色只记录所见颜色，不作健康判断；备份文件不加密，包含全部护理记录，请自行妥善保管。
