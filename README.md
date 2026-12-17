# ThirtySecondsMC ——《30秒·末日余生》

把中文名字《60秒》的核心生存循环改编进 Minecraft 的 Spigot 插件：**30 秒箱子搜刮 → 避难所日循环 → 事件与选项 → 结局与彩蛋图鉴**。全程只使用虚拟箱子（Chest UI）与成书（Written Book），不放置方块、不生成实体、不改玩家属性、不改世界、不写玩家 NBT。

- 插件名：`ThirtySecondsMC`
- 版本：`1.0.0`（最终 jar 位于 `build/libs/ThirtySecondsMC-1.0.0.jar`）
- 语言：**中文**（默认且内置唯一界面语言为 `zh_cn`，注释、日志、提示、剧情全部中文）
- 编译基线：Spigot API `1.20.1-R0.1-SNAPSHOT`，Kotlin/JVM，字节码目标 Java 17
- 运行范围：Paper / Spigot 及其衍生端；已实际启动验证 Paper 1.20.1、1.20.4、1.20.6、1.21.1、1.21.4、1.21.5、1.21.10、1.21.11、26.1.1、26.4

> **非官方声明**：本项目是非官方、非商业的粉丝向学习项目，与《60秒》及其权利方没有任何关联，也未获其授权、认可或赞助。本项目不包含游戏本体、原始资源或原文；《60秒》的名称、角色及相关权利归其各自权利人所有。插件原创代码与中文改编文本采用 MIT License，该许可仅覆盖本项目原创部分。

---

## 一、已实现内容

| 模块 | 实现情况 |
| --- | --- |
| 状态机 | `IDLE → SUPPLY → SHELTER → ENDING → RESULT → IDLE`；每名玩家独立 `GameSession` |
| 开局搜刮 | 6×9 箱子、可配置 3–300 秒（默认 30 秒）、**场上同时维持 10 个物质点（6–20）**、默认每 4 秒换格；每拿走一个物资点会立刻在别处补充一个新物资点（`scavenge.refill_points: true`），所以计时结束前可一直“拿满 4 件 → 送回避难所 → 再拿 4 件”；背包默认 4 格（4–9）；满包直接点新物资会提示先存包、不扣物资；标题实时显示背包与已存数量；若把 `refill_points` 设为 `false`，只生成 `supply_spots` 件，全部拿完后立刻结算进入避难所，不会空等倒计时 |
| 满配模式 | `/30s start full`；权限 `thirtyseconds.fullgear` 或 `full_gear.require_permission: false`；预设含 80 罐汤、80 瓶水及全套工具 |
| 晨间配给 | **按原版采用 1/4 罐配给制**：每名角色每餐消耗 1 份（1/4 罐），4 人份 = 1 罐 / 1 瓶；开罐/开瓶后的零头（1–3 份）跨天保留；角色食物、饮水分别点选/取消，**选中项带附魔光效（隐藏附魔文字）**；底部有“全员分配汤 / 全员分配水”快捷按钮（再点一次全员取消）；有人受伤或生病且库存有急救包时出现急救包按钮，每轮只能指定一人，确认时消耗 1 个、治愈疾病/移除受伤并恢复健康至 100；支持清空、确认；界面显示库存与“本轮计划”，**没选择时不显示任何“已选 0 份”行**，只提示尚未分配及直接确认会跳过今天配给 |
| 避难所循环 | 每天 1–3 个随机事件（可固定数量）→ 晚间结算饥饿/口渴/疾病/伤病/理智/健康 → 下一天；第 20 天与死亡等结局条件每日判定 |
| 事件系统 | 46 个数据驱动事件；本次新增 7 个原版事件：橱柜后的密室、外出打猎、找回弹药、弹药商人、高风险牌局、黑暗里的流浪狗、老朋友回来（喂狗后可成为守卫，在“来者不善”里多出“让狗守门”选项）；另覆盖敲门人、商人、士兵/军队、逃难者、医生、绿林好汉、狼獾少年、变异人、假救援、鼠患、辐射蟑螂、漏水、火灾、地震、巨蛛、蘑菇、急救、争吵、抑郁、失眠、空投、藏宝图、旧电视、猫、口琴、摩尔斯电码、地图后保险箱、发光黏液、墙中低语、远征等 |
| 剧情书 | **每天从新的一卷开始**，事件出现时立刻打开这卷成书，**第一页就是当天标题/当天剧情，不再从第 1 天翻起**；合上手记并恢复移动/按键后自动回到选项箱子；同一天的事件与结果追加到当天卷；单卷满 80 页继续自动拆卷；结局单独另起一卷；`/30s book [卷号]` 可用卷号重读之前任意一天 |
| 选项箱子 | 2–4 个选项，一格一项；图标 + 名称 + 简述 lore；条件不足的选项显示为屏障并说明；点击即选，权重抽取结果，应用效果并关闭界面 |
| 远征 | 专用准备箱子：选 1 名成员 + 最多 3 种补给；成功率由基础值、角色、健康、理智、疾病/受伤和物品加成共同决定；成功带回物资，失败按权重受伤/生病/失踪/死亡；取消可返回事件 |
| 角色 | 泰德（铁镐·蓝色）、多洛蕾丝（红郁金香·粉色）、玛丽·简（向日葵·黄色）、蒂米（粘液球·绿色）；四种不同图标与名字颜色，不再使用相同的史蒂夫人头；饱食、口渴、健康、理智 0–100；饥饿、口渴、生病、受伤、发疯、变异、死亡、失踪状态联动 |
| 物资 | 24 种；17 种来自原版 `item_*`（汤、水、急救包、收音机、手电、防毒面具、地图、斧头、猎枪、弹药、扑克牌、跳棋、童军手册、杀虫喷雾、口琴、挂锁、行李箱），另有绷带、猫粮、泰迪熊、相册、金猫雕像、旧电视、咖啡豆 |
| 结局 | 7 个：军队救援、新物种（蒂米变异）、疯人院（全家疯狂）、独自幸存、全家幸存、无一幸免、劫后余生；按 `priority` 判定 |
| 彩蛋 | 9 个：迪斯科蟑螂、摩尔斯电码、第七频道、跳舞的猫、地图后的保险箱、金猫雕像、旧时光、全家疯狂、完美救援线；未解锁图鉴显示 `???` 与线索 |
| 存档 | `plugins/ThirtySecondsMC/data/<uuid>.yml`；每天开始、每个事件前、结果后立即保存；停服/退出自动保存；断点恢复当前阶段与当前事件、远征、配给等 |
| 指令 | `help / start [full] / resume / abandon / book [卷号] / stats / list / reload / admin reset <玩家>` |
| 兼容 | 运行期版本探测 + Material 别名表（`GRASS→SHORT_GRASS`、`GRASS_PATH→DIRT_PATH` 等）；不使用 `setMaxStackSize` 等高版本才有的签名 |
| 界面保护 | 所有自有虚拟容器点击/拖拽一律取消；关闭监听只处理插件上下文；成书禁止编辑；不监听无关玩家/世界事件 |

---

## 二、快速开始

环境要求：**JDK 17**（运行插件本体只需 Java 17+；Paper 1.20.6+ 服务端自身需要更高 Java 版本）。项目自带 Gradle Wrapper，首次构建需要网络下载依赖；本机已缓存依赖时可直接离线构建。

```powershell
# 在项目根目录
$env:JAVA_HOME = "C:\path\to\jdk-17"
.\gradlew.bat clean build

# 产物（约 2.2 MB，已内嵌 Kotlin 标准库）
build\libs\ThirtySecondsMC-1.0.0.jar
```

Linux / macOS 使用 `./gradlew clean build`。如果 JDK 17 不在 `gradle.properties` 里 `org.gradle.java.installations.paths` 指定的位置，请改成自己的路径或删掉该行让 Gradle 自动探测。

安装：

1. 把 `build/libs/ThirtySecondsMC-1.0.0.jar` 放入服务端 `plugins/`。
2. 启动一次服务端，自动生成 `plugins/ThirtySecondsMC/` 下的配置、语言、剧情和玩法数据。
3. 进入游戏执行 `/30s help`；快速体验可执行 `/30s start full`。
4. 修改配置或 YAML 后执行 `/30s reload`（需要管理员权限）。

默认配置下玩家有 `thirtyseconds.use` 权限；管理员指令需要 `thirtyseconds.admin`，满配权限检查开启时需要 `thirtyseconds.fullgear`。

---

## 三、指令与权限

| 指令 | 说明 | 权限 |
| --- | --- | --- |
| `/30s help` | 中文帮助（显示当前版本） | 无 |
| `/30s start` | 正常开局：30 秒箱子搜刮 | `thirtyseconds.use` |
| `/30s start full` | 满配开局，直接进入第一天配给 | `thirtyseconds.use` + 满配开关/权限 |
| `/30s resume` | 续玩存档；或重新打开当前应处的界面（配给/事件/远征/结算） | `thirtyseconds.use` |
| `/30s abandon` | 放弃当前局，清空本局存档；图鉴与统计保留 | `thirtyseconds.use` |
| `/30s book [卷号]` | 重读手记最新一卷或指定旧卷（事件进行中不需要用它） | `thirtyseconds.use` |
| `/30s stats` | 箱子 UI 状态面板：天数、阶段、四名角色属性、库存物资；无存档时显示玩家档案 | `thirtyseconds.use` |
| `/30s list` | 打开彩蛋图鉴书 | `thirtyseconds.use` |
| `/30s reload` | 重载配置、语言、剧情与玩法数据；数据错误时返回中文原因且不静默吞错 | `thirtyseconds.admin` |
| `/30s admin reset <玩家>` | 清空指定玩家插件存档（在线玩家会被关闭当前界面并收到通知） | `thirtyseconds.admin` |

指令别名：`/thirtyseconds`、`/tsmc`。补全支持子指令、`start full`、`admin reset` 在线玩家名以及 `book` 卷号。

---

## 四、玩法与还原说明

### 4.1 一局流程

1. `start` 倒计时内点击物质点，物资进入底部背包栏。背包一次最多装 4 件；装满后点击右下角第 44 格箱子**“送回避难所”**，物资立即入库并清空背包，随后可以继续拿下一批 4 件。标题会显示 `背包 x/4 | 已存 N`；满包时直接点新物资只会提示先存包，不会吞掉物资。
2. 每拿走一件物资，场上会立刻在另一个空位补充一个新的物资点（原版是满屋子固定物品；插件用“保持场上 10 个点”来还原，不再限制整局只能拿 10 件）。计时内可以一直“拿满 4 件 → 送回 → 再拿 4 件”；倒计时归零（或提前关箱）时，背包里最后一批也自动入库，并打开“避难所储藏室”箱子显示所有带回来的物资与数量；点击绿色按钮（或直接关闭箱子）进入第 1 天晨间配给。
3. 配给界面左下角的箱子按钮“查看避难所储藏室”可随时再次打开完整库存；所有物资都保存在插件独立存档中，可用于配给、事件条件与远征加成。
4. 每天先配给：每名角色每餐 1/4 罐，给谁点谁的汤/水按钮，选中项带附魔光效；也可以点底部的“全员分配罐头汤 / 瓶装水”一次分配全员（再点一次取消）。有人受伤或生病时，该行第 7 格会出现急救包按钮；界面标题物品显示当前几罐几瓶、已开罐余量、以及“本轮计划”；绿色确认按钮只列出本轮实际分配了的食物/饮水/急救包。什么都没选时显示“尚未分配任何食物或饮水 / 直接确认将跳过今天的配给”，确认后不扣库存、**手记里也不写配给段落**，直接进入事件。只分配了食物时手记只写分汤、不提饮水；只分配了饮水时只写分水、不提食物。确认后抽取 1–3 个事件；**每天的手记单独成卷，事件一经抽取就立即弹出当天这一卷**展示当天剧情，第 1 页即当天开头；看完合上书，移动一下鼠标或按任意操作键，选项箱子会自动弹出，不需要输入任何命令。选择结果后，同一天的后续事件继续追加进当天卷并再次自动打开手记；到第二天则换成新的一卷。
5. 选项结果应用效果并解锁彩蛋；晚间结算状态；满足结局条件立即触发结局。
6. 结局先在手记中追加“结局”段落并打开成书；约 5 秒后弹出结算箱，可重读结局或返回主菜单。返回后本局结束，图鉴/统计保留，可再次 `/30s start`。

### 4.2 关键路线

- **军队救援（最佳结局）**：满配自带收音机、地图、手电、扑克牌与急救包。先听“军队广播”记录信号 → 按顺序完成“救援第一步（带扑克牌去公交站）”“救援第二步（手电筒向飞机发信号）”“救援第三步（带地图去留标记）”。第三步若全员在场且持有急救包，可走“全员一起去标记”的完美路线，同时解锁“完美救援线”彩蛋。
- **新物种结局**：第 6 天起的“发光的黏液”事件中，让蒂米戴防毒面具触碰绿色胶质；蒂米变异并立即触发结局。
- **全家幸存**：第 20 天晚间结算时四名成员全部存活且未失踪。
- **无一幸免 / 独自幸存 / 全家疯狂**：“独自幸存”要求第 12 天及以后只剩 1 名在场成员；“疯人院”要求至少 2 名在场成员且全部发疯；“无一幸免”在最后一人也倒下时触发。
- **彩蛋稳定触发路径**（满配下尤其易验证）：集齐泰迪熊 + 相册立即解锁“旧时光”；选择听猫粮与收音机跳舞解锁“跳舞的猫”；撬开地图后的保险箱（无论好坏结果都会记录发现）解锁“地图后的保险箱”；按藏宝图找到红 X 必得金猫雕像解锁“金猫雕像”。口琴、旧电视、摩尔斯电码、全家疯狂、完美救援线为额外彩蛋。

### 4.3 玩法参考与改编边界

按需求第 8 节流程，对本机《60秒》游戏目录做了字符串提取（输出保存在已忽略的 `extract/`，不进入 jar、不提交仓库）：

- `Assembly-CSharp.dll` 中定位到 `SurvivalEvent`、`EventCondition`、`EventEffect` 等事件数据类及原版枚举（如 `RAIDERS / ARMY_RESCUE / RECONSTRUCTION / CATS`、成就 `ACH_DISCO / ACH_MUTANT / ACH_GOOD_ENDING` 等）。
- `resources.assets` 用 UnityPy 读取对象清单，确认 `item_*` 共 17 种基础物资名称。
- `sharedassets0.assets` 的 `TextAsset Book` 是 2,799 行本地化 CSV；从中抽取英文原始文本，用于事件旁白、选项与结果改写。`sharedassets5.assets` 提供结局相关文本线索。
- 所有提取原文、代码字符串与反编译临时文件均只留在 `extract/` 供核对；插件运行只读取 `plugins/ThirtySecondsMC/` 下可编辑的 YAML，不访问游戏目录。
- **搜刮机制核对**：原版 `PlayerInventory` 按物品重量显示上限，`DropEverythingToBunker()` 会把身上的全部物品放进 `ShelterInventory` 后清空背包，玩家再回屋里继续拿；屋子里是一整关的固定物品池（`setup.LevelItems`），并不是整局只给 10 件。插件用“场上始终补充到 `supply_spots` 个点”和“4 件一批送回后继续拿”还原这种满屋搬运循环；`refill_points: false` 时才退化为有限池，并在拿空瞬间立即结算。
- **配给机制核对**：原版 `RationManager` 的 `_foodPerPerson = 0.25`、`_waterPerPerson = 0.25`，即每人每餐 1/4 罐；`FoodWithConsumption/WaterWithConsumption` 显示扣除计划消耗后的库存，角色界面是每个成员独立的食物/饮水开关，没有“已选 0 份”文案。插件据此改为四分之一罐、开罐零头跨天保留、只列出实际分配项。

**直接来自原版或紧贴原版**：17 种基础物资、敲门人、来者不善、流浪商人、绿林好汉、逃难者、上门医生、狼獾少年、多手变异人、鼠患、辐射蟑螂、管道泄漏、避难所漏水、火灾、余震、巨蛛入侵、墙角蘑菇、急救包、配给争吵、情绪低落、失眠、擦洗身体、空投箱、藏宝图、旧电视、猫、口琴迪斯科、摩尔斯电码、地图后保险箱、发光的黏液、墙中低语、军队救援三步、假救援等。

**按需求文档补齐/改编**：猫粮、泰迪熊、相册、金猫雕像、旧电视、咖啡豆、绷带等扩展物资；第 4.8 节点名的“金猫雕像、无线电摩尔斯、电视频道、跳舞的猫、隐藏物资、全家疯狂、完美救援线”彩蛋；所有文本以中文重新撰写（保留原版事件 ID 便于对照）。

与原版的差异：计时由 60 秒改为 30 秒；原版复杂的动态理智/物资扣除被提炼为可读的数值规则；结局条件由 YAML 表达式决定；按用户要求不内置英文提示包，全部面向玩家的提示为中文。

---

## 五、配置、数据与扩展

`plugins/ThirtySecondsMC/` 目录：

```
config.yml                 数值与开关
lang/zh_cn.yml             全部界面/系统提示
game/items.yml             物资
game/events.yml            事件机制、条件、权重、结果效果
game/endings.yml           结局条件与文案
game/easter_eggs.yml       彩蛋条件、奖励与出处
stories/zh_cn.yml          全部旁白、选项文本、结果文本、系统段落
data/<uuid>.yml            每名玩家独立存档
```

### 5.1 config.yml 要点

- `scavenge.*`：倒计时、场上同时存在的物质点数量（6–20，默认 10）、换格 tick、背包格数（4–9）、`refill_points`（默认 `true`，拿走后立刻补充新点，计时结束前可持续分批搬运；设为 `false` 时只出 `supply_spots` 件，拿完立刻结算进入避难所）、6×9 网格固定 54。
- `full_gear.*`：满配总开关、是否必须权限、预设物品与数量。默认给足 80 罐汤、80 瓶水、3 个急救包、4 卷绷带及全套工具/隐藏物品，方便直接体验长线内容；可按需要收紧。
- `shelter.*`：`events_per_day`（固定时生效）、`events_per_day_random`、最小/最大事件数；食物/饮水物品 ID、恢复量、饥饿/口渴衰减、健康与理智伤害、生病概率；`sanity_decay` 默认 2，以便“全家幸存”与“全员发疯”两条路线都可达成。**配给按原版 1/4 罐计算**：4 人份 = 1 罐/瓶，零头跨天保留（该比例写在 `RationMath` 中；`food_restore`/`water_restore` 仍是每人份的恢复量）。
- `expedition.*`：补给上限、基础/最低/最高成功率、角色加成、奖励权重、失败四类结果权重（受伤/生病/失踪/死亡）、出征消耗与失败伤害。
- `book.*`：排版宽度、每页行数、每页字符上限、每卷最大页数、单事件最大页数（超过则 `/30s reload` 报错）。
- `autosave_seconds`：后台自动保存间隔；关键节点另有立即保存。

**结局天数阈值在 `game/endings.yml` 的 `condition` 中维护**（如“全家幸存”的 `day >= 20`、“独自幸存”的 `day >= 12`），修改后 `/30s reload` 即生效。

### 5.2 条件表达式（events / endings / easter_eggs 的 `require`、`condition`）

支持 `and / or / not`、括号、`== != > >= < <=`、`+ - * / %`、字符串/数字/布尔字面量，以及中文别名 `且 或 ！ ≥ ≤ ≠`。

变量：`day`、`alive_count`、`dead_count`、`all_alive`、`any_alive`、`all_crazy`、`any_crazy`、`ending`、`events_today`、`events_done`。

函数：`has("物品"[,数量])`、`flag("标记")`、`flag_value("标记")`、`status("角色","状态")`、`alive("角色")`、`present("角色")`、`dead("角色")`、`missing("角色")`、`crazy("角色")`、`stat("角色","hunger|thirst|health|sanity")`、`ending_is("结局ID")`。角色 ID：`dad / mom / daughter / son`。

示例：

```yaml
require: 'flag("army_signal") and flag_value("army_progress") == 0 and has("radio") and has("cards")'
condition: 'ending == "army_rescue" and all_alive and flag("perfect_rescue")'
```

### 5.3 效果 DSL（`outcomes[].effects`、`easter_eggs.*.rewards`）

- `give:物品:数量` / `take:物品:数量`
- `health:角色:±值`、`hunger:...`、`thirst:...`、`sanity:...`；角色可为 `all`、`present`、`alive` 或具体 ID
- `status:角色:add|remove:状态`（`sick/hurt/crazy/mutant/dead/missing/hungry/thirsty`）
- `kill:角色`、`missing:角色`、`mutate:角色`、`cure:all|角色`
- `flag:set|clear|inc|dec:标记[:数值]`
- `defend:数量`（击退袭击统计）

所有效果会在加载/重载时校验；引用未知物品、未知角色、非法数值会直接报出中文错误。

### 5.4 事件与剧情结构

`game/events.yml` 只写机制：`type / weight / min_day / max_day / recurrence(0=一局一次) / require / options[]`。每个选项包含 `id / icon / require / decision(yes|no) / outcomes[]`；`outcomes[].ref` 指向 `stories/zh_cn.yml` 中的结果段落；`ending` 可强制触发某个结局 ID；`action: expedition` 打开远征准备箱（不写 `outcomes`）。每个选项的剧情键：

```yaml
events:
  事件id:
    title: "标题"
    narrations: [ "旁白 1", "旁白 2" ]
    options:
      选项id:
        text: "选项名"
        lore: [ "鼠标悬停说明" ]
        outcomes:
          ref名字: "结果段落"
```

`stories/zh_cn.yml` 还包含 `expedition.success_narrations`、`expedition.failure_narrations.{hurt,sick,missing,dead}`、`system.*`、`egg.<id>.unlock`。占位符 `{name}`、`{items}` 等在远征文本中替换。

### 5.5 界面与书籍样式

- 物资图标、界面物品栏均由配置的 Material 解析，`1.20.3+` 的 `GRASS` 与 `1.21.5+` 的 `GRASS_PATH` 等通过 `VersionCompat` 字符串别名表解析，代码不引用新版已删除的枚举常量。
- 书页分页器独立于 Bukkit（`BookPaginator`），按显示宽度换行（中文/全角/表情=2，ASCII=1，`§` 格式对不拆），单页默认 13 行、250 字符；`JournalService` 在加入新段落后若超过 `max_pages_per_volume` 自动新建卷。
- 成书标题最长 32 字符、页数上限 100，默认卷上限 80 页，保证不会出现客户端无法打开的成书。

---

## 六、工程结构

```
ThirtySecondsMC/
├─ build.gradle.kts / settings.gradle.kts / gradle.properties
├─ gradlew / gradlew.bat / gradle/wrapper/*
├─ src/main/kotlin/org/ymyu/thirtySecondsMC/
│  ├─ ThirtySecondsMC.kt           插件入口、生命周期、reloadAll
│  ├─ compat/VersionCompat.kt      版本探测 + Material 别名
│  ├─ config/ConfigManager.kt      config.yml 类型化读取与范围钳制
│  ├─ model/Models.kt              角色/状态/物品/事件/结局/彩蛋/会话/档案
│  ├─ game/Conditions.kt           条件表达式、上下文、效果引擎
│  ├─ game/SupplyService.kt        30 秒搜刮
│  ├─ game/ShelterService.kt       配给、事件、远征、晚间结算
│  ├─ game/EndingManager.kt        结局判定与 RESULT 流程
│  ├─ game/EggManager.kt           彩蛋判定、奖励、图鉴解锁
│  ├─ game/GameManager.kt          指令入口、周期任务、界面点击分发
│  ├─ data/                        Lang/Story/GameData/PlayerData/Journal/Codec
│  ├─ ui/                          UIService/ChestHolder/BookService/BookPaginator
│  ├─ listeners/Listeners.kt       箱子点击、拖拽、关闭、成书编辑、进退服
│  └─ commands/GameCommand.kt      /30s 指令与补全
├─ src/main/resources/
│  ├─ plugin.yml / config.yml
│  ├─ lang/zh_cn.yml
│  ├─ game/{items,events,endings,easter_eggs}.yml
│  └─ stories/zh_cn.yml
└─ src/test/kotlin/…               12 个单元/数据校验测试
```

---

## 七、构建与测试

### 7.1 单元测试与数据校验

```powershell
.\gradlew.bat build          # 编译 + 18 个测试 + shadowJar
.\gradlew.bat junitTest      # 只跑测试
```

测试任务说明：Windows + 中文工作区路径下，Gradle 9 默认测试 worker 的 `@argfile` 编码会把测试类路径弄乱，因此 `test` 任务在构建脚本中禁用，改由 `junitTest`（`JavaExec` + JUnit Platform Console）执行；`check` 与 `build` 都依赖 `junitTest`，在当前中文目录直接 `.\gradlew.bat clean build` 已通过。

覆盖（18 个测试，全部通过）：

- `ConditionParserTest`：布尔/算术/中文别名、角色状态函数、非法表达式拒绝；
- `EffectEngineTest`：物品、属性钳制、状态、死亡递归修复、派生饥饿/口渴、错误校验；
- `BookPaginatorTest`：中英文显示宽度、每页行数/字符数、段落与长词、格式代码保留、空文本；
- `BookVolumeTest`：每天另起新卷、最新卷第一段为当天标题、旧卷内容保持不变、首日不产生空卷；
- `RationMathTest`：4 人份 = 1 罐、1 人开罐余 3 份、余量跨天吃完不开新罐、4 人先用零头再开新罐、0 分配不消耗、库存不足拒绝；
- `SessionCodecTest`：会话全部持久字段（含食物/饮水开罐零头）的往返一致；
- `DataFilesTest`：24 物资 / 46 事件 / 7 结局 / 9 彩蛋阈值；所有事件旁白、选项、结果、效果、结局引用可解析；数值/条件场景匹配（军队、新物种、全家、独存、全疯、全灭、多种彩蛋）；配给手记只提供“双项 / 仅食物 / 仅饮水 / 急救包”实际发生时的段落，没有通用 0 配给段落。

### 7.2 真实服务端 + Mineflayer 客户端冒烟（2026-12-17）

> 冒烟用的 Paper 实例、机器人日志、报告、`tools/bot/node_modules` 与机器人脚本均被 `.gitignore` 忽略，不属于插件交付物，也不会打包进 jar。

已实测：

| 场景 | 结果 |
| --- | --- |
| 正常运行 `1.20.1` | 插件启用；加载 24 物资 / 46 事件 / 7 结局 / 9 彩蛋 |
| 搜刮模式（无限补充默认） | 初始 10 物质点、标题 `30s → 29s`（含已存数量）、4 秒换格、拾取入包、满 4 格提示且不丢物资；**每次拿走一件后场上仍维持 10 个物质点**；连续三批 4 件送回（标题依次 `已存 4 / 8 / 12`）后再拿 1 件留在背包，倒计时归零结算；储藏室、配给界面储藏室按钮、状态面板三处均核对为 **13 件**，已超过初始 10 个点，确认没有整局 10 件上限 |
| 配给界面、附魔与四分之一罐 | 未分配时标题显示 `罐头汤库存：80 罐 / 瓶装水库存：80 瓶 / 尚未分配任何食物或饮水`，确认按钮只显示“尚未分配”与“直接确认跳过”，无“已选 0 份”行；点“全员分配罐头汤”后确认按钮只出现 `食物：4 人份（开 1 罐，正好分完）`，无饮水行、无“余 0”文案；选中食物按钮 `enchants` 为 1 级 `unbreaking`，取消后附魔消失；只给泰德分配食物后确认按钮仅出现 `食物：1 人份（开 1 罐，罐内余 3/4 份留到明天）`，饮水按钮无附魔；确认后状态面板库存为 `罐头汤 79 / 瓶装水 80`，手记只写“今天只给 1 人分了汤，没有动饮水”，不存在 0 瓶 0 人份 |
| 附魔跨版本 | Paper 1.20.1 物品 NBT 的 `Enchantments`、1.20.6 与 1.21.5 物品组件的 `enchantments` 实测都带到选中按钮，取消后消失 |
| 不分配直接确认 | `ration_none` 模式直接确认配给：界面显示“尚未分配……直接确认将跳过今天的配给”，确认后进入事件；服务端保存的当天手记段落里“晨间配给：”命中数为 0，只保留“—— 第 1 天 ——”；`starve` 模式全程不分配直接确认，第 8 天正常进入 `all_dead` 结局 |
| 角色图标 | 四名角色分别为 `IRON_PICKAXE / RED_TULIP / SUNFLOWER / SLIME_BALL`，名字颜色各不相同，无史蒂夫人头；远征界面同样使用这套图标 |
| 旧数据目录升级 | 模拟旧版 `lang/zh_cn.yml`（删除 storage.* 等新键、恢复旧版标题/满包提示、无 `lang_version`）后直接换新 jar 重启：启动日志提示“已为新版本补齐默认配置键”，缺失键自动补回、修改过的内置 UI 文案按 `lang_version` 升级，储藏室名称与用途全部中文，无 `storageitem_name / item_use / item_rarity` 原始键 |
| 分卷与当天页 | `BookVolumeTest` 验证第 1 天卷只含开场与第 1 天内容；进入第 2 天后最新卷第一段必须是“—— 第 2 天 ——”；事件书默认打开最新卷，因此从当天第一页开始 |
| 满配军队路线 | 第 7 天左右达成“军队救援”，同时记录多个彩蛋；最终矩阵每版均 `army_rescue` 成功 |
| 自动看书→选项流程 | 实测每次事件抽取都收到 `open_book` 书本打开封包；模拟合书后的移动输入后，无需任何命令自动弹出事件选项箱子并继续选择，完整跑通至结局 |
| 全家幸存 | 连续自动完成 20 天配给与事件，达成 `family_survives`，20 天无异常，7 个彩蛋入档 |
| 蒂米变异 | 第 6 天触发“发光的黏液”并选择让蒂米触碰，达成 `timmy_mutant` |
| 全员死亡 | 连续 8 天不配给，最终达成 `all_dead` |
| 彩蛋收集 | 单独运行只追求彩蛋，至少 3 个彩蛋解锁后退出（`family_memory` + `hidden_behind_map` + `disco_roach` 等） |
| 指令 | help、空存档 resume/abandon/book、stats 面板、list 图鉴、start full、对局中 stats+resume、reload、admin reset（含在线通知）全部通过 |
| 断点续玩 | 真实停服后重启 Paper 1.20.1，读取 `data/<uuid>.yml` 的 `session`，`/30s resume` 重新打开下一事件并继续选择成功 |
| 远征 | 通过事件选项打开远征箱、选成员与补给；成功（带回弹药等）与失败（受伤等）两条分支均实测 |
| 跨版本完整对局 | Paper **1.20.1 / 1.20.4 / 1.20.6 / 1.21.1 / 1.21.4 / 1.21.5** 各跑完一整局满配军队路线并进入 `army_rescue` 结算，均无插件报错 |
| 最新版本加载 | Paper **1.21.10 / 1.21.11 / 26.1.1 / 26.4** 均启动启用插件并正常停服，无插件告警/异常 |

说明：Mineflayer 4.39.1 的协议数据不支持 1.21.10+ / 26.x 客户端登录，因此这些最新版做的是真实服务端启动+插件启用/停服加载验证；1.21.5 及以下版本做了完整机器人对局。插件本身不使用任何 1.21.5 之后新增或移除的 API。

### 7.3 手动验收建议

1. `/30s start`：观察 30 秒标题倒计时、4 秒换格、点满背包后的提示、自然归零进入配给。
2. `/30s start full`：连续点配给栏、选事件、打开一次远征、查看 `/30s stats` 与 `/30s list`。
3. 打开一次事件后直接关服或 `/stop`，重启后 `/30s resume` 检查同一事件是否恢复。
4. 修改 `config.yml` 的 `scavenge.time_seconds: 10` 后 `/30s reload`，再 `/30s start` 观察 10 秒倒计时。

---

## 八、兼容与限制说明

- **API 兼容**：只引用 1.20.1 已存在的 Material 与 Spigot API；`GRASS/GRASS_PATH/SCUTE/RAW_FISH/COOKED_FISH/SIGN/WALL_SIGN` 等一律走字符串别名表；不调用 `ItemMeta#setMaxStackSize`、不依赖 data component API、不依赖资源包/自定义字体/记分板。
- **界面兼容**：倒计时标题通过 `InventoryView#setTitle`（1.20.1 已存在）；若某实现不支持则仅记录 fine 日志，不影响界面逻辑。
- **零侵入**：所有方块、实体、世界、玩家血量/饥饿、NBT、记分板均不触碰；仅操作插件创建的容器并取消其点击/拖拽。玩家退出、放弃、服务器停服均不影响原版进度。
- **数据隔离**：所有角色、物资、旗帜、手纪卷、图鉴与统计均在插件目录；`items.yml` 中部分词条保留 `en` 字段仅作为原版名称参考/未来翻译素材，**中文模式下不会显示**，发行包不提供英文提示文件。
- **多人**：每名玩家一份会话与界面上下文；支持同服多人各自游玩。协作/联机同局不在首版范围。
- **线程模型**：使用 Bukkit 主线程调度器；未适配 Folia 区域线程。
- **版权**：请仅在拥有原版游戏的前提下自行提取文本；仓库不附带游戏本体、资源或提取产物。
