# BlueArchiveSkills (Paper 1.20.1)

《蔚蓝档案》必杀技插件。首个技能：**空崎ヒナ「終幕：イシュ・ボシェテ」**。
枪械载体使用工作区的 **GunSystem**：新增一把以角色名做 ID 的 `hina`（**The End: Destroyer**）弩，
常规射击、瞄准、换弹、弹匣、后坐力、变焦全部沿用 GunSystem 的原有实现；
本插件只负责必杀技的时间轴、粒子演出、伤害结算与冷却。

## 交付物

| 文件 | 说明 |
| --- | --- |
| `target/BlueArchiveSkills-1.20.1.jar` | 技能插件本体 |
| `target/GunSystem-1.0.0.jar` | 已加入 `destroyer` 机枪与配方的 GunSystem |

## 安装

1. 服务器要求：Paper 1.20.1，Java 21（GunSystem 以 Java 21 构建）。
2. 先把 **GunSystem** 放进 `plugins/`，再把 **BlueArchiveSkills** 放进 `plugins/`。
3. **ProtocolLib 可选**：装上后默认启用运镜版动画；不装则自动使用原生粒子版。
4. 重启服务器。

启动日志应出现：

```text
BlueArchiveSkills enabled: skills=1, gunSystem=true, animation=protocol
```

`animation=protocol` 表示已检测到 ProtocolLib 并启用运镜后端；`vanilla` 表示原生后端。

## 使用

| 操作 | 说明 |
| --- | --- |
| 获得武器 | `/bas weapon <character>`（管理员，如 `/bas weapon hina`） |
| 释放技能 | 手持 `destroyer`，**潜行 + 左键** |
| 命令释放 | `/bas cast hina` |
| 查看技能 | `/bas list` |
| 切换后端 | `/bas animation <auto\|vanilla\|protocol>` |
| 重载 | `/bas reload` |

键位刻意避开 GunSystem 已占用的操作：

```text
右键          开火（GunSystem）
潜行 + 右键    换弹（GunSystem）
潜行 + F       瞄准（GunSystem，ProtocolLib 时带真实 FOV 变焦）
潜行 + 左键    本插件必杀技
```

## 原作设定与实现对应

| 原作 | 本插件 |
| --- | --- |
| Denouement: Ishbosheth（7 费） | 冷却 75 秒；释放消耗一整组（64 发）Destroyer Rounds |
| 细长扇形、10 次命中判定、开火时间很长 | 扫射阶段 60t，共 10 次判定，每次重新扫描扇形 |
| 站桩输出，翼爪插地固定 | 全程不施加悬浮/上抛，双翼向下张开、翼尖落到地面并带火花 |
| 三环光环（紫黑锯齿环 / 黑环 / 发光紫环） | `HinaEffects.halo`：三层圆环反向旋转 + 3/9 点尖刺 + 中心紫色锥体 |
| 紫罗兰色能量弹 | 全套粒子使用 `#C77DFF / #8A2BE2 / #2A0A3A`，枪口白热 `#F3E8FF` |
| 会破坏掩体 | `break-cover`（默认关闭，开启也只拆树叶/玻璃/木板） |
| 武器 The End: Destroyer | GunSystem 新增 `hina` 弩（角色名做 ID），CustomModelData `1101`，面板照搬机关枪（9 伤害 / 10 射速 / 100 弹匣 / 穿透 2 / 60 射程），并带英文个人 Lore |

## 时间轴（默认 120 tick = 6 秒）

| 阶段 | Tick | 表现 |
| --- | --- | --- |
| 蓄力 | 0–24 | 三环光环加速旋转、双翼展开、脚下紫色尘环、信标音 |
| 抬枪 | 24–36 | 粒子向枪口汇聚、枪口白热、音阶上升 |
| 扫射 | 36–96 | 每 tick 紫色弹幕，枪口在 ±25° 横扫；每 6t 一次判定（单次 12 伤害 + 落点冲击），共 10 次 = 120 |
| 齐射 | 96–108 | 球壳爆发、雷声与爆炸、扇形终结伤害 60 |
| 回落 | 108–120 | 光环与双翼淡出、枪口灭火音 |

## 两套动画实现

| 后端 | 能力 |
| --- | --- |
| `vanilla` | 纯 Bukkit 粒子 + 音效 + 标题，不做任何镜头/视野干预 |
| `protocol` | 在相同粒子基础上，额外用 ProtocolLib 做 **FOV 变焦**（改写客户端 `ABILITIES.walkSpeed`）和 **第三人称运镜**（隐形盔甲架 + `CAMERA` 包，绕玩家缓慢环绕），技能结束必定还原镜头与视野 |

`animation.mode: auto` 时：检测到 ProtocolLib 就用 `protocol`，否则 `vanilla`。
强制 `protocol` 但缺少 ProtocolLib 时会自动退回并打印告警，不会报错。

## 配置

见 `src/main/resources/config.yml`，所有数值都可改：阶段 tick、命中次数、单次伤害、
扇形长度/半角、横扫幅度、终结伤害与半径、击退、是否消耗弹药、是否破坏掩体、是否只放动画。

## 已知边界

- 未做 2D 立绘 Cut-in：原版协议没有全屏贴图/调色能力，需要客户端资源包才能实现。
- 运镜版使用真实实体作为镜头锚点，若服务器装了限制实体生成的插件，需放行 `ARMOR_STAND`。
- 伤害为服务器端判定，不还原原作的护甲类型（爆发/神秘）克制表。
- 未做 10 次判定之间的"敌方进入扇形后仍被命中"以外的原作细节（如掩体遮挡判定）。

## 构建

在 **Java 21** 下构建。BlueArchiveSkills 编译期依赖 GunSystem 的 jar，先构建
[GunSystem](https://github.com/Lite-Galaxy3309/GunSystem) 并把产物装进本地 Maven 仓库：

```bash
# 1. 构建 GunSystem
git clone https://github.com/Lite-Galaxy3309/GunSystem.git
cd GunSystem && mvn -B clean install

# 2. 构建技能插件
cd ..
git clone https://github.com/Lite-Galaxy3309/BlueArchiveSkills-1.20.1.git
cd BlueArchiveSkills-1.20.1 && mvn -B clean package
```

产物：`target/BlueArchiveSkills-1.20.1.jar`。

## 桐藤ナギサ / Kirifuji Nagisa（Trinity · Tea Party · Special）

EX：**Time On Target**（3 费、爆发、圆形范围、**20 次命中**、对轻甲目标减防 15 秒）。

| 项目 | 内容 |
| --- | --- |
| 武器 | `nagisa` = **Royal Blend**（手枪面板：6 伤害 / 4 射速 / 12 弹匣 / 30 射程） |
| 弹药 | `nagisa_bullet` = **Royal Rounds**（一次合成 16 发，释放消耗 16 发） |
| 武器配方 | `NDN / DCD / NDN`：四角下界合金锭、上下左右钻石块、中心弩 |
| 弹药配方 | `AGA / DRD / AGA`：四角紫水晶碎片、上下金锭、左右钻石、中心箭（一次 16 发） |
| 伤害 | `hits 20 × hit-damage 5 = 100`，破甲期间额外 ×1.25（上限 125）；刻意低于日奈的 180，因为成本只有她的 1/4 |
| 破甲 | 首次命中给范围内轻甲目标（护甲值 < 10）挂 15 秒破甲，头顶金色碎裂粒子 |
| 运镜 | `camera: overhead`，高空炮兵观测视角（仅 ProtocolLib 后端） |

时间轴（90 tick = 4.5 秒）：

| 阶段 | Tick | 表现 |
| --- | --- | --- |
| 茶会 | 0–20 | 脚下白金色茶会圆环、茶杯热气、钟琴音 |
| 锁定 | 20–30 | 目标圈出现、7 道天光柱压下、身后 5 门榴弹炮就位 |
| 炮击 | 30–70 | 20 发炮弹高空坠落，每 2t 一发；每 4 发一层地面冲击环；最后一发齐射收尾 |
| 余韵 | 70–90 | 余烟、飘落花瓣、茶杯声 |

触发方式与日奈一致：手持 **Royal Blend**，潜行 + 左键；或 `/bas cast nagisa`。给枪：`/bas weapon nagisa`。

## 天童アリス / Tendou Aris（Millennium · Game Development Dept.）

EX：**Light Sword（光の剣）**。原作：6 费、**直线贯穿**、311%~591%，按充能层数 ×1.5 / ×2（满层约 1182%），发射后充能清零。

### 武器：Sword of Light（弩载体 → 能量炮，机制重写）

| 项目 | 内容 |
| --- | --- |
| 载体 | 弩（CROSSBOW，无限耐久，PDC 标记 `aris_cannon`） |
| 右键 | 发射一条 **40 格、半径 1.2** 的贯穿光束，路径上所有实体各吃一次伤害 |
| 伤害 | `cannon.damage: 12`（普通开火） |
| 冷却 | `cannon.cooldown-ticks: 20` |
| 弹药 | 无（造价即门槛） |
| 配方 | `NAN / ACA / NAN`：四角下界合金块、四边紫水晶块、中心弩 |

### EX：Light Sword

| 项目 | 内容 |
| --- | --- |
| 触发 | 手持 Sword of Light，潜行 + 左键 |
| 伤害 | `damage: 240`（满充能 1182% 对应的量级，高于日奈 180） |
| 射程 | `range: 48`，`radius: 2.0`，**贯穿不衰减** |
| 运镜 | `camera: beam`，镜头贴在右后上方顺着光束看 |
| 时间轴 | 30t 充能（三环收束 + 枪口蓄能）→ 10t 主光束 + 余辉 → 10t 枪口余烟 |

指令：`/bas weapon aris` 领取能量炮，`/bas cast aris` 直接释放。

## 聖園ミカ / Misono Mika（Trinity）

EX：**Kyrie Eleison**。原作：COST 6、延迟约 3.6 秒后在圆形范围内引爆，810%~1540% 攻击力，并按目标**当前 HP** 再乘 1~2 倍（血越满倍率越高）。

| 项目 | 内容 |
| --- | --- |
| 武器 | `mika` = **Quis ut Deus**（冲锋枪面板：6 伤害 / 12 射速 / 30 弹匣 / 35 射程） |
| 弹药 | `mika_bullet` = **Holy Rounds**（一次合成 16 发，释放消耗 32 发 = 两组） |
| 武器配方 | `NGN / GCG / NGN`：四角下界合金块、上下左右金块、中心弩（目前最贵） |
| 弹药配方 | `NDN / DAD / NDN`：四角下界合金锭、上下左右钻石块、中心箭（一次 16 发） |
| 伤害 | 基础 260，按目标当前 HP 比例最多 ×1.8（满血约 468），半径 7 |
| 运镜 | `camera: overhead`：延迟引爆时高空俯视 |

时间轴（112 tick = 5.6 秒）：

| 阶段 | Tick | 表现 |
| --- | --- | --- |
| 蓄力 | 0–72 | 圣环旋转、天使翼展开、脚下圣光、目标点光柱聚集 |
| 引爆 | 72–92 | 白金色球壳爆发 + 冲击环 + 巨大爆炸 + 羽毛雨 |
| 余韵 | 92–112 | 羽毛飘落、余烟 |

触发：手持 Quis ut Deus，潜行 + 左键；或 `/bas cast mika`。给枪：`/bas weapon mika`。

## 定点施放（渚 / 爱丽丝）

原作中这两位可以自选施放点位。操作：

```text
潜行 + 左键   进入选点模式
转动视角       选择朝向（只取 X/Z 的 yaw，Y 轴不参与）
滚轮           调整距离（仅渚的抛物线模式）
左键           确认释放
潜行 + 左键    取消
右键           取消（选点期间临时屏蔽开火）
```

- **渚（Time On Target）**：抛物线预览 + 落点范围圈，滚轮在 4~24 格间调整，落点即炮击圆心。
- **爱丽丝（Light Sword）**：只预览**朝向**，从枪口画一条直线到 48 格外，不画抛物线、不调距离；确认后光束沿该水平方向贯穿。

预览、朝向、距离全部是纯客户端粒子，选点期间不消耗弹药；只有确认释放才扣弹药与冷却。