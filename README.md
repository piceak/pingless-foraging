# Pingless Foraging

Minecraft **26.2** · Fabric Loader **0.19.5** · Fabric API **0.161.0+26.2** · Java **25**

Hypixel Galatea 伐木的纯客户端视觉预测。只处理 **Fig / Mangrove / Helix** 三种树。

---

## 1. 先把机制说清楚

Sweep 不只管"砍几块"，它同时决定**破坏耗时**。两条公式都来自 Hypixel 官方口径
（wiki `Sweep` 页引用了 staff `mrkeith` 的 Discord 发言）：

**破坏耗时**

```
seconds = 1 / ((1.1 × sweep) / toughness)
        = toughness / (1.1 × sweep)
```

**一次砍几块**（不含直接命中那块）

```
if (toughness <= 1) return min(35, (int) sweep);

x      = (sweep + sqrt(sweep) - toughness) / pow(toughness, 0.511);
blocks = 4 * log10(1 + pow(x, 1.9));
return min(20, blocks);          // Galatea 上限 20（2026-08-24 由 35 下调）
```

**Toughness**（wiki `Toughness` 页）

| 树 | 树枝 | 树干 / 根 |
|---|---|---|
| Fig | 5 | 10 |
| Mangrove | 25 | 50 |
| Helix | 150 | 150 |

举例：Sweep 200 砍 Helix → `150 / 220 = 0.68s`，一次 1 + 8 = 9 块。
Sweep 200 砍 Fig 树干 → `10 / 220 = 0.045s`，一次 1 + 15 = 16 块。

---

## 2. 它到底做了什么

1. 左键命中木头 → 判断树种；
2. 用上面的公式算出「多久砍完」和「这一下砍几块」；
3. 从命中点做 BFS，把连着的同种木头按距离取前 N 块；
4. **只找同一方块 ID 的木头**：白 Helix 和红 Helix 是两种方块，游戏里 Sweep 不会从白的传到红的，
   所以 BFS 遇到不同 ID 就停，不会串到旁边的另一棵树；
5. 一开始就给你砍的那几块套上破坏裂纹，进度按「公式时长 + ping 补偿」推进；
6. 进度走完就把裂纹撤掉，**方块本身一个字都不改**，什么时候消失完全等服务器。

其中第 2 步的时间不是直接拿你填的 Sweep 算的，中间过一道 **ping 补偿**：
视觉时长 = 公式时长 + 一个 ping，反解出一个更小的 Sweep（**计算值**）再去画进度条。
不这么做的话，ping 300 时你会比服务端早 300ms 看到"挖完"，但东西其实还在。
详见第 6 节。

它**不改方块、不改渲染、不发任何数据包、不动碰撞箱和判定、不自动化任何操作**。
唯一的效果就是那条破坏裂纹比服务端确认来得早。

---

## 3. 安装

1. Minecraft 26.2 + Fabric Loader ≥ 0.19.5；
2. 把这三个放进 `mods/`：
   `fabric-api-0.161.0+26.2.jar`、`fabric-language-kotlin-1.14.2+kotlin.2.4.21.jar`、
   `pingless-foraging-1.18.0.jar`；
   **旧的 `pingless-foraging-*.jar` 必须删掉**，同 id 两个版本会打架；
3. 需要 Java 25（26.2 的硬要求）。

---

## 4. 首次配置（约 10 秒）

**方块 ID 已经内置了，不用绑定**（2026-11 在 Galatea 实测抓到的）：

| 树 | 方块 ID |
|---|---|
| Fig | `minecraft:stripped_spruce_wood` |
| Mangrove | `minecraft:mangrove_wood` |
| Helix 白 | `minecraft:stripped_birch_wood` |
| Helix 红 | `minecraft:stripped_mangrove_wood` |

进服务器后只剩一件事——填 Sweep：

```
/pinglessforaging sweep 320
```

第一次进世界会自动弹一段提示（进世界 3 秒后）。想再看：`/pinglessforaging guide`。

每种树只认自己那一种方块 ID，BFS 遇到别的 ID 就停——所以白色 Helix 旁边的红色 Helix
不会被带进来。Hypixel 换材质/换方块时，用 `/pinglessforaging status`
看当前识别到几条映射，确认不了就改配置里的 `blockMap`。

---

## 5. 命令

| 命令 | 作用 |
|---|---|
| `/pinglessforaging` | **打开配置界面**（不带参数就是这个） |
| `/pinglessforaging guide` | 同上级，打开配置界面并停在 Guide 页 |
| `/pinglessforaging help` | 所有指令一览（聊天栏文字版） |
| `/pinglessforaging toggle` | 开关视觉预测 |
| `/pinglessforaging status` | 设定 Sweep、ping 补偿、三种树的计算值 |
| `/pinglessforaging sweep <值>` | 填真实的 Sweep（面板值），唯一必填项 |
| `/pinglessforaging ping` | 看当前 ping、减掉免额后补多少、落哪一档 |
| `/pinglessforaging ping <毫秒>` | 直接改 ping 固定值（例 `ping 180`） |

### 5.1 配置界面（MoulConfig）

界面用的是 NEU 那套 **MoulConfig**（`org.notenoughupdates.moulconfig:modern-26.2:4.8.0`），
本体打进 jar；**Kotlin 运行时不打包，需要装 `fabric-language-kotlin`**（≥1.14.2，
也就是 kotlin 2.4.21 那一版，和 MoulConfig 编译时用的版本一致）。

左边一列两个分类：

- **Guide** —— 五段说明（这是什么、填 Sweep、设 ping、高级选项、命令），每段是「居中标题 + 整段正文」。
  MoulConfig 自带的 InfoText 卡片高度固定、描述被挤在左边三分之一，长段落塞进去会被缩字号再裁掉，
  所以本 mod 自己实现了 `ParagraphEditor`：标题居中、正文按面板宽度换行、字号恒定、卡片高度跟着行数走。
  最后是「我已经阅读」开关（纯标记）。
- **Animation** —— 日常只用两个：**Sweep**（文本框，四位数能完整显示）和 **ping**（固定值，
  默认 60）。下面「高级」折叠里有：减去 ping 的免额（默认 60，数字越大动画越快）、
  额外延迟、超时倍率、搜索半径、单次最多块数。改完立即生效，和
  `config/pingless-foraging.json` 双向同步（界面改 → 写 JSON；命令改 → 界面跟着变）。

Guide 页的「我已经阅读」是个开关，**没有任何实际作用**，只是个标记。

体积：jar **568 KB**（MoulConfig 本体 522 KB + 本 mod 代码），Kotlin 运行时交给
`fabric-language-kotlin`，没有重复打包。
本 mod 本体是 **LGPL-3.0**，MoulConfig 也是 LGPL-3.0。jar 根目录 `LICENSE` 是 LGPL-3.0 全文，
第三方库的许可证放在 `licenses/`（libninepatch 的 MPL-2.0）。

**语言跟随游戏设置**：游戏语言是任何中文（`zh_cn` / `zh_tw` / `zh_hk` / `zh_mo` 等）时，
mod 所有文本输出简体中文；其余语言一律输出英文（en_us）。换语言不用重启游戏，
下一条命令就是新语言。判断逻辑在 `Lang.java`，文案成对写在调用处（中/英各一句）。

---

## 6. Sweep 与 ping 补偿

### 6.1 Sweep 只手动填

自动读面板已经删掉了（会误读装备 lore 里的同名数值）。只有一个入口：

```
/pinglessforaging sweep 320
```

填你在 SkyBlock 属性面板上看到的**真实值**，不用自己预先扣。扣多少由 mod 按 ping 算。

### 6.2 为什么要扣，以及 60ms 免额

客户端算完 `t = toughness / (1.1 × sweep)` 就认为挖完了，但服务端要靠你发过去的包才知道，
它的方块更新还要再走一趟回来。往返那一趟就是你的 ping。ping 300 就是早 300ms，
视觉上那一格已经空了，服务端其实还在算。

**60ms 以内不补偿**：客户端自己的预测偏差、服务端 tick 抖动本来就在这个量级里，
扣了反而会慢到难受。所以先减 60，剩下的才参与计算：

```
delay = max(0, ping - 60)
t_visual = toughness / (1.1 × S_set) + delay / 1000
```

反过来解，真正拿去渲染的 Sweep 是：

```
1/S_calc = 1/S_set + 1.1 × (delay / 1000) / toughness
S_calc   = S_set × toughness / (toughness + 1.1 × delay/1000 × S_set)
```

**计算值 = 设定值 − 扣除值**，扣除值 = `S_set − S_calc`。
计算值最低兜到 1，扣除值永远 ≥ 0 且严格小于设定值，不会出现负数。

注意 toughness 消不掉，所以扣除值跟树种走。同样是 `S_set=1400 / ping=300`（实际 delay 240）：

| 树 | 扣除值 | 计算值 |
|---|---|---|
| Helix（T=150） | 996 | 404 |
| Mangrove 树干（T=50） | 1233 | 167 |
| Fig 树干（T=10） | 1363 | 37 |

Fig 会被扣掉几乎全部——因为它本来 1400 sweep 只要 6.5ms 就砍完，要拖到 246ms 只能这么扣。
这是正常的，不是算错。

### 6.3 表

- ping 落在 0～60：不扣（表里 0 / 30 / 60 三行都是 0）。
- 超过 60 的部分按 **30ms 一档**向上取整（宁可慢一点也不要提前），封顶 520。
- Sweep 0～1400，列宽 100，共 15 列；ping 行 0,30,…,510 再补一行 520。
- 完整表：仓库里的 `dist/sweep-deduction-table.csv`（fig 树枝/树干、mangrove 树枝/树干、helix 各一张）。

ping 用的是你在配置里填的固定值，不做采样、不自动读。

---

## 7. 校准

配置文件：`config/pingless-foraging.json`（界面也在改这个文件，两边一致）。
标了「界面上有」的，直接去 `/pinglessforaging` → Animation 页拖，不用手改 JSON。

| 字段 | 说明 |
|---|---|
| `sweep` | 你填的真实 Sweep（界面上有） |
| `pingOverrideMs` | 固定 ping，默认 60；游戏内用 `ping <毫秒>` 改（界面上有） |
| `pingFreeMs` | 减去多少 ping 不补偿，默认 60。数字越大，挖掘动画越快（界面上有） |
| `firstRunTip` | 是否还弹首次引导，弹过就自动置 false |
| `latencyOffsetMs` | 在 ping 补偿之外额外加的毫秒数，一般不用动（界面上有） |
| `timeoutMultiplier` | 超过 `耗时 × 这个倍数` 还没走完，就撤掉这一轮进度条（保险用，正常走不到；界面上有） |
| `searchRadius` | BFS 半径，默认 6（界面上有） |
| `maxHideBlocks` | 单次最多给多少块画裂纹，默认 32，防一刀刷出一大片（界面上有） |
| `minPredictMs` / `maxPredictMs` | 耗时夹紧区间，默认 50 / 3000 |
| `blockMap` | 方块 ID → `树种:部位`，内置四条，一般不用动 |

---

## 8. 风险（请读）

这个 mod 现在**不改变任何方块的渲染**：不隐藏、不改材质、不做 X-ray，
只是让原版那条破坏裂纹在自己算出来的时间点开始播放、走完就撤。

它仍然属于「客户端用自己算的结果代替服务器确认」这一类做法，Hypixel 对
Aesthetic / 客户端信息类 mod 的解释权在官方，**是否算违规由 Hypixel 判定，不由这个 mod 判定**。
用不用、在什么场景用，自己权衡。

---

## 9. 已知限制

- 砍伐范围按「离命中点最近的 N 块同 ID 方块」取，偶尔会有一两块猜偏。
- 只认同一种方块 ID。如果某棵树的树干和树枝是**不同**方块，树枝不会被一起处理
  （但也不会误伤旁边别的树，这正是白/红 Helix 不串味的原因）。
- ping 补偿的模型是「视觉时长 = 公式时长 + 一个 ping」，属于理论值；Hypixel 服务端还有自己的
  tick 结算节奏（50ms 粒度），实际可能还差半格 tick，靠 `latencyOffsetMs` 微调。
- 只在 26.2 上编译并启动验证过（Mixin 注入正常），Hypixel 线上表现需要你实测。

---

## 10. 自己编译

```bash
# 需要 JDK 25
./gradlew build
# 产物：build/libs/pingless-foraging-1.18.0.jar
```

26.x 的 Minecraft 不再混淆，所以没有 `mappings` 配置，用的就是 Mojang 官方类名。

MoulConfig 从 NEU 仓库拉取，需要联网；版本在 `gradle.properties` 的
`moulconfig_version`，Kotlin 运行时版本在 `flk_version`（运行时由 Fabric Language Kotlin 提供）。它自带的 `fabric.mod.json` 与 accesswidener
在打包时被排除，accesswidener 内容合并进了本 mod 的 `pingless_foraging.accesswidener`。
