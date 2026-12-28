# 宝宝护理

面向 **魅族 MX5（Android 5.1 / API 22 / Flyme 6.3.5.0A）** 的离线婴儿护理日志。使用原生 Java + XML View，没有运行时第三方依赖、没有账号、没有联网权限。

当前交付版本：**v0.4.1**。安装包在 [dist/babycare-v0.4.1.apk](dist/babycare-v0.4.1.apk)。

GitHub Release：[v0.4.1](https://github.com/historyliao/babycare/releases/tag/v0.4.1) · [发布说明（含适用系统版本）](docs/RELEASES/v0.4.1.md)

> 已在 **实体 MX5 / Android 5.1 / Flyme 6.3.5.0A** 上安装并完成核心流程验收，包括三类记录、Flyme 时间选择器、夜间模式、文件选择器导出、清空后的备份恢复，以及强杀应用后的数据与进行中睡眠保留。另有 Android 5.1.1 模拟器上的跨午夜样本和删改回归。详见[验证记录](docs/VERIFICATION.md)。

v0.2.0 新增**大便颜色**：可选黄色、绿色、棕色、黑色、红色、灰白色、其他或未记录。颜色在录入、编辑、时间线、今日汇总、统计分布、备份中完整支持，并兼容 v0.1.x 的备份格式与数据库。

v0.3.0 新增**列表筛选**：今日时间线与统计页明细均可在“全部 / 吃奶 / 大小便 / 睡眠”四列间切换。“全部”是每次启动的默认选项，按时间倒序展示；“大小便”同时包含小便、大便及混合尿布。筛选只作用于下方列表，不改变上方全天汇总、底部分类记录或进行中的睡眠提示。

v0.4.0 做了产品体验重排，并新增**身高体重记录**：今天页改为单行紧凑汇总 + “上次吃奶 / 上次尿布 / 当前睡眠”最近条；四列筛选固定在底部并显示条数，筛选后只筛列表；顶栏夜间模式一键切换；点汇总或最近条进入统计时自动带上对应筛选；摘要文案统一为更易读的“未记录 / 少 1 · 中 2”，触控目标不小于 48dp。成长页可记录、编辑、删除身高（cm，1 位小数）和体重（kg，2 位小数），可只填一项；与日常时间线分开，不占四列护理筛选。备份升级为 `schemaVersion: 3` 并兼容 v1/v2；设置页显示上次备份时间，今天页在 7 天未备份时给可“稍后 3 天”的低频提醒。

v0.4.1 将**体重的输入、编辑和显示单位统一为斤**（1 斤 = 500 克），最多 2 位小数，例如录入 `8.5` 显示为“体重 8.5 斤”。内部仍按克保存，所以数据库、备份 `schemaVersion: 3` 与旧成长数值完全兼容，不需要迁移；已有以克存储的数据会自动换算显示。

## 界面

v0.4.0 界面（实体 MX5）：

| 今天：紧凑概览、最近条、固定筛选 | 夜间模式一键切换且保留筛选 | 进行中的睡眠可筛选 | 统计明细沿用筛选 |
| --- | --- | --- | --- |
| ![今天](docs/device-screenshots/today-v040.png) | ![夜间与筛选](docs/device-screenshots/today-v040-night.png) | ![进行中睡眠](docs/device-screenshots/today-v040-ongoing.png) | ![统计](docs/device-screenshots/stats-v040-feeding.png) |

成长与备份（实体 MX5，v0.4.1）：[成长空状态](docs/device-screenshots/growth-v041-empty.png) · [记录身高体重表单](docs/device-screenshots/growth-v041-form.png) · [体重 8.5 斤的填写状态（验收时临时数据）](docs/device-screenshots/growth-v041-filled.png) · [保存后的成长记录](docs/device-screenshots/growth-v041-list.png) · [设置中的数据与备份](docs/device-screenshots/settings-v040-backup.png) · [空筛选状态](docs/device-screenshots/today-v040-diaper-empty.png)

更早的[模拟器截图](docs/screenshots/)与[实体 MX5 截图](docs/device-screenshots/)保留为 v0.1–v0.3 的验收记录。

大便颜色界面（实体 MX5）：[尿布表单与已选颜色](docs/device-screenshots/diaper-color-yellow.png) · [颜色选择器](docs/device-screenshots/stool-color-picker.png) · [夜间选择器](docs/device-screenshots/stool-color-picker-night.png) · [当日颜色统计](docs/device-screenshots/stats-stool-colors.png) · [今日汇总与时间线](docs/device-screenshots/today-stool-colors.png)

四列筛选界面（实体 MX5）：[全部](docs/device-screenshots/filter-all.png) · [吃奶](docs/device-screenshots/filter-feeding.png) · [大小便（验收时临时录入）](docs/device-screenshots/filter-diaper.png) · [睡眠](docs/device-screenshots/filter-sleep.png) · [统计明细中的吃奶筛选](docs/device-screenshots/filter-stats-feeding.png)

## 已实现

- **吃奶**：亲喂 / 瓶喂；发生时间默认现在；可选奶量（1–2000 ml）和时长（1–1440 分钟）；常用奶量快捷项和上次用量。亲喂不要求填毫升，空奶量一直显示为“未计量”，不会当 0。
- **尿布**：一次记录可同时包含小便和大便，各选少 / 中 / 多 / 未记录；两类分别计数，一条混合尿布在两类中各计一次。大便还可选填颜色：黄色、绿色、棕色、黑色、红色、灰白色、其他或未记录；选择项带固定色点，颜色不是必填项，未填时始终明确显示“颜色未记录”。
- **睡眠**：今天没有进行中睡眠时，点“睡觉”直接开始；点“醒了”结束；8 秒内可撤销。可补录任意已结束的睡眠，可修正起止时间或重新标记为仍在睡。睡眠区间不得重叠，最多一段进行中。进行中的睡眠现在是时间线里一条高亮记录，也计入“全部”和“睡眠”的筛选条数。
- **查看与修正**：任意历史日期、日期选择和“回到今天”；时间线点任一条即可修改或确认删除；编辑后汇总立即重算。
- **每日汇总与最近状态**：顶部一行四项紧凑汇总（吃奶、小便、大便、睡眠），“最近”条显示上次吃奶的时间/方式/奶量、上次尿布和当前是正在睡还是醒着多久。两者都是已有记录派生的事实，不做预测或提醒判断。“统计”页保留完整计算说明和计入当天的原始记录。
- **列表筛选**：当天记录和统计页明细的四列按钮固定在底部，不随列表滚走，并直接显示每列条数（如“全部 3 / 吃奶 1 / 大小便 0 / 睡眠 2”）。“全部”默认按发生时间倒序；筛选只影响下方列表、不改上方全天汇总；没有匹配记录时显示“这个筛选下还没有记录”。今天页点任一汇总格/最近格进入统计会带同类筛选，顶栏“统计”进入“全部”。重新启动默认回到“全部”，夜间重绘等界面重建会保留当前筛选。
- **跨午夜**：按本地自然日 00:00–24:00 切片计算睡眠。22:00–07:00 会拆成当天 2 小时 + 次日 7 小时，合计不重不漏；进行中的睡眠计入已睡时间并标“进行中”。
- **身高体重 / 成长**：顶栏“成长”进入独立页面；一次测量可只记身高、只记体重或两者都记（至少一项）。身高显示为 cm（内部毫米，最多 1 位小数），体重显示为斤（内部克，1 斤 = 500 克，最多 2 位小数，例如“体重 8.5 斤”）；历史按测量时间从新到旧，点记录可编辑、确认删除。目前不显示生长曲线、百分位或正常/异常判断，也不混入当天喂养时间线。
- **夜间模式**：今天页顶栏的月亮/太阳按钮一步切换，设置页开关仍可用；纯黑背景、暖色文字，状态保存在本机。切换引起页面重建时保留当前筛选。
- **离线备份与提醒**：通过系统文件选择器导出带版本号的完整 JSON（当前 `schemaVersion: 3`，含 `growth`；v2 的 `stoolColor` 与 v1/v2 备份均可导入）。恢复前校验格式、版本、字段、ID、时间、颜色、成长数值及睡眠重叠，并先自动保存恢复前副本（位于应用专属外部目录 `Android/data/com.babycare.app/files/backups/`，不可用时退到内部目录）。设置页显示最近一次导出时间与身高体重条数；今天页有数据且 7 天未导出时显示“还没有备份 / 已 N 天未备份”的轻量卡片，可点“去备份”或“稍后”静默 3 天；导出成功后自动消失。
- **隐私**：清单中没有 `uses-permission`；`allowBackup=false`；不包含联网、统计或广告代码。卸载前请先导出备份。

## 安装到 MX5

1. 把 [APK](dist/babycare-v0.4.1.apk) 拷贝到手机存储，用文件管理器点开并允许本次安装；或打开 USB 调试后用电脑执行：

   ```bash
   adb install -r babycare-v0.4.1.apk
   ```

   如果电脑安装返回 `INSTALL_FAILED_USER_RESTRICTED`，这是 Flyme 的额外限制：进入 **手机管家 → 权限管理 → USB 安装管理**，把“宝宝护理”从“询问”改为“允许”即可。总开关可以保持开启；安装后如需收紧权限，可改回“询问”。
2. 首次启动直接进入“今天”，不需要账号、联网或权限确认。
3. 以后升级请**覆盖安装，不要先卸载**，并保留本地的 `keystore/` 与 `keystore.properties`。卸载或清除应用数据会删除全部日志。
4. **Flyme 文件选择器提示**：导出时如果只看到“最近”，点顶部菜单 →“显示内部存储设备”，选择内部存储空间后保存；恢复时在内部存储空间点搜索，输入 `babycare-backup` 即可找到备份。应用设置页的“数据与备份”区域也有这条提醒。

APK SHA-256（也见 [SHA256SUMS.txt](dist/SHA256SUMS.txt)）：

```text
4c16c8782d9e54b72d5fd90ae7b5c4cbab319c7ccdc95d9f912f3b437c7e0981  babycare-v0.4.1.apk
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
- 没有 AndroidX、Compose、Room、WebView、Flutter 或运行时第三方依赖；安装包约 123 KB。
- 签名：APK 同时带 v1 与 v2 签名，证书 SHA-256 为 `3d2ff627fbb1f33ee1b73af24feb4fe63dd7a279db3f770ee7941b412c3b538c`。发布密钥仅用于本地安装，相关文件已加入 `.gitignore`。
- 若缺少 `keystore.properties`，`assembleRelease` 仍可生成未签名包；要产出可覆盖升级的签名包需保留并传入原密钥。
- 本机临时工具链位于已忽略的 `.toolchain/`；`local.properties` 和它都是机器相关文件。

自动检查结果：**48 个 JVM 单元测试全部通过，Lint 0 errors**；没有 API 级别兼容性告警。102 条 warning 属于中文界面硬编码、旧系统不要求 RTL、竖屏锁定等提示。数据库与备份 schema 仍为 3（v0.4.0 已新增 `growth` 表/字段），v0.4.1 只改体重显示与录入单位，不改表结构或备份字段。v0.4.1 已在 MX5 上以 v0.4.0 → v0.4.1 覆盖安装验证，保留了设备上已有的 1 条吃奶和 2 条睡眠记录。完整的手工验证与剩余边界见 [docs/VERIFICATION.md](docs/VERIFICATION.md)。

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
