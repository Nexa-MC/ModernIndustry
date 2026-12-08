# 《现代工业》Modern Industry — MI Core

Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21 · Mojmap + Parchment 2024.11.17 · ModDevGradle 2.0.149 · Gradle 9.2.1（Wrapper）

当前是通往 v1.0.0 的第一个内部里程碑（MVP）。本次提交是工程骨架和底层框架，还没有具体设施。

## 构建与运行

需要 JDK 21。电脑上同时装了 JDK 26 时，先把 `JAVA_HOME` 指向 21（Gradle 9.2 不能在 26 上运行）：

```powershell
$env:JAVA_HOME = "D:\Program Files\Java\jdk-21.0.10"
.\gradlew build                              # 编译 + 单元测试，产物在 mi-neoforge/build/libs
.\gradlew :mi-neoforge:runClient             # 开发客户端
.\gradlew :mi-neoforge:runGameTestServer     # 跑全部 GameTest 后退出
```

IntelliJ IDEA：直接打开根目录，Gradle JVM 选 JDK 21。

## 模块（主规格 7.1）

依赖严格单向，除 `mi-neoforge` 外的模块都只编译原版 Minecraft（MDG Vanilla 模式），不接触加载器 API，二期 Fabric 可以直接复用。

| 模块 | 内容 |
|---|---|
| `mi-api` | 对外接口与数据类型：单位、纯度、材料、形态、机器状态与原因码、多方块（StructureLogic / StructureContext / 端口 / 模块）、能力集、能源介质与电压等级、工艺环境、流体热物性 |
| `mi-platform` | 薄平台层：注册器、平台事件、启动期资源扫描、方块实体类型构造；实现经 ServiceLoader 发现 |
| `mi-core` | 注册表、数据组件（`mi:purity`、`mi:temperature`）、服务端配置值、统一机器状态机、异常工况磨损、单方块网络图（增量连通分量） |
| `mi-material` | 材料 / 形态 / 纯度，启动期加载材料并自动生成材料物品，合金区间判定 |
| `mi-multiblock` | 结构定义解析、8 向匹配、模块化段匹配（含 tail 回退）、SavedData 位置索引、局部复验、延迟一致性校验、分桶调度器、控制器、扳手 |
| `mi-process` | `mi:process` 统一工艺配方、条件求值（温度 / 压力 / 能力 / 洁净度 / 纯度 / 欠压减速）、进度累加 |
| `mi-energy` | 焦耳能量缓冲、电网按优先级分配与 I²R 线损、蒸汽焓降、刚体传动求解 |
| `mi-logistics` | 带温度流体、混合 / 散热 / 相变计算、流体热物性数据 |
| `mi-machines` | 结构方块、原型控制器、通用初始化入口（以后放 15 台设施） |
| `mi-neoforge` | NeoForge 实现：注册、事件转发、`LevelChunk#setBlockState` Mixin、ModConfigSpec、着色、GameTest、打包成单一 jar |

## 数据格式

| 数据 | 路径 | 何时加载 |
|---|---|---|
| 材料 | `data/<ns>/mi/material/*.json`（模组 jar）或 `config/mi/material/<ns>/*.json` | 启动时（要生成物品，必须早于注册表冻结） |
| 合金 | `data/<ns>/mi/alloy/*.json` | 数据包，可 /reload |
| 多方块结构 | `data/<ns>/mi/structure/*.json` | 数据包，可 /reload；已成型结构会按新定义重验 |
| 流体热物性 | `data/<ns>/mi/fluid/<流体>.json` | 数据包 |
| 工艺配方 | `data/<ns>/recipe/*.json`，`"type": "mi:process"` | 数据包 |

JSON 里温度写摄氏度、压力写 bar；代码内部一律整数定点（0.1 K、Pa、J、mB）。

## 资源

`python tools/gen_assets.py` 重新生成占位贴图、方块状态、模型，以及每个材料物品的模型（新增材料后需要重跑）。美术资源到位后直接覆盖同名 PNG。

## 本次没有做的（后续里程碑）

- 15 台主设施与 3 个附属结构本身，以及通用 `mi:process_machine` 逻辑
- 端口方块与 NeoForge 能力（物品 / 流体 / FE）接入，端口唤醒 IDLE 结构（目前空闲结构每秒轮询一次）
- 熔融金属流体的自动生成、管道 / 储罐 / 管网求解、电缆与电网接入世界
- 组合式与空间式结构、建造投影与错误全息、网络包同步、GUI
- 污染、矿床世界生成、工业手册；Ponder 作为可选前置的 3D 演示
