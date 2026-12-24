# AnvilThermalTest

AnvilThermalTest 是面向 Minecraft `26.4.1` 的热能系统实验仓库。`thermal` 只包含热能库代码，`test` 是可独立启动的 NeoForge 客户端测试模组，提供高温金属方块、加热器、定日镜、热能收集器和热能探针。

热能库把温度等级、储热时间、热源曲线、材料形态、周期结算和集热器范围互斥分开。宿主只需要为方块实体实现 `HeatStorage`，使用 `ThermalRules` 登记材料和热源，再在维度 tick 中通过 `ThermalCycle` 提交设备输入。测试模组使用 AnvilLib 的 Registrum 注册对象，使用 Network 模块注册探针包，使用 RPC 模块发送机器读数。

## 注册新温阶

`HeatTier` 是注册表分配的不可变对象。内置温阶从 `HeatTiers.NORMAL` 到 `HeatTiers.OVERHEATED`，排序值从 `0` 到 `500`，相邻两级预留 `100` 的间距。扩展模组只需在双方初始化时注册自己的温阶，再将它用于材料和加热曲线，例如：

```java
HeatTier blueHot = HeatTiers.REGISTRY.register(Identifier.fromNamespaceAndPath("example", "blue_hot"), 450);
HeatCurve beam = HeatCurve.fixed(blueHot, 80);
rules.registerMaterial(Identifier.fromNamespaceAndPath("example", "metal"), Map.of(
    HeatTiers.NORMAL, coldBlock,
    HeatTiers.INCANDESCENT, incandescentBlock,
    blueHot, blueHotBlock
));
```

- `450` 把新温阶插在白炽和超温之间。标识符和排序值在同一张表中均须唯一。所有扩展完成注册后，由宿主统一调用 `freeze()`；测试模组在 `FMLLoadCompleteEvent` 结束时冻结。
- 曲线每衰减一级就向下移动一个已注册温阶，衰减到普通时不再提供热量。材料冷却只经过自己登记的形态，例如上面的金属从白炽直接回到普通。
- `codec()` 和 `streamCodec()` 只写 `命名空间:路径`，不写排序值。客户端与服务端需要登记相同的定义，但注册顺序可以不同；未知标识符会解码失败。探针使用 `tier.<命名空间>.<路径>` 翻译键，找不到翻译时显示原标识符。探针网络协议版本为 `2`。方块实体只保存剩余储热时间。
- 如需独立温标，可创建 `new HeatTierRegistry(normalId)` 并传给 `new ThermalRules(registry)`，使用 `registry.none()` 表示无热量。不同表的温阶不能比较或混合结算。

## 构建与测试

项目使用 JDK 25、Gradle Wrapper `9.7.1`、NeoForge `26.4.1.3-beta` 和 AnvilLib `2.0.1+snapshot.764`。在 Windows 中执行以下命令：

- `./gradlew.bat build --offline`：编译两个模块并运行热能库的纯算法单元测试（包括集热器跨区段重叠检测、温阶状态机推进与多曲线衰减采样合并）。
- `./gradlew.bat :test:runData --offline`：验证 NeoForge 数据生成和 Registrum 注册。
- `./gradlew.bat :test:runGameTestServer --offline`：运行热能方块、热源转化、集热器互斥和存档恢复的 GameTest。
- `./gradlew.bat :test:runClientTest --offline`：以 JVM 调试模式启动真实客户端，自动执行命令、验证热能和网络通信，然后退出。
- `./gradlew.bat :test:runClient`：启动 `test/run-26.4.1/` 客户端实验环境。

### 调试客户端回归测试

在有图形环境的机器上运行 `:test:runClientTest`。任务已启用 JDWP，不要再传 `--debug-jvm`。Gradle 的 JDI 调试器只在 `127.0.0.1` 上监听临时端口，客户端 JVM 回连后立即关闭监听。每次运行都在 `test/build/client-test/` 下新建独立的创造模式超平坦世界，不读取普通客户端存档。测试代码位于 [clientTest 源码集](test/src/clientTest/java/dev/anvilcraft/thermaltest)，不加入普通客户端、GameTest 或发布包。

- 测试玩家执行 `/function anvilthermaltest:demo`（内部调用 `kit`），确认物品和方块已同步，再通过游戏交互接口使用探针、空手调节定日镜。
- [调试脚本](test/client-test.gradle) 在 `ProbePacket.handleOnClient` 和 `MachineReadout.display` 设置断点。测试对照交互当刻的服务端方块实体，检查客户端收到的蓝热温阶、剩余时间、功率 `1024 kW` 以及 RPC 参数 `mirrors=128`，并确认两个回调都在客户端线程执行。
- 测试检查加热器升温、定日镜焦点蓝热和两格外白炽、停机后自然降温，以及岩浆块转化当轮输出 `2 kW`、下一轮空载和两个集热器重叠停机。

成功时日志包含 `THERMAL_CLIENT_TEST_PASS`。若断言失败、超时或客户端提前退出，任务失败；查看 `test/build/client-test/logs/latest.log` 中的 `[ThermalTest]` 记录定位步骤。调试脚本以本次运行的完成断点为准，不从旧日志判断成功。

### 手动实验

进入客户端后，在创造模式执行 `/function anvilthermaltest:kit` 领取实验物品，执行 `/function anvilthermaltest:demo` 生成小型实验场。热能探针右击读取温度、剩余时间、比较器信号和集热器功率；创造模式潜行右击可以直接向目标方块施加热脉冲。

`test` 模组单独注册了 `anvilthermaltest:blue_hot`（蓝热）。在空地运行 `demo` 后，向南看可用探针读取蓝热钨块，初始储热 `2400` 刻，集热功率 `1024 kW`。也可潜行右击白炽钨块使其升为蓝热，或将定日镜切到强度 `128`，观察焦点处的钨块进入蓝热、偏离焦点两格的钨块进入白炽。

## 代码规范

Java 源码遵循 `Anvil-Dev/AnvilCraft` 根目录的 `style.xml`，详见 [AGENTS.md](AGENTS.md)。所有公开类型与非 `@Override` 公开方法使用 `///` Markdown Javadoc；实现类型放在独立源文件中，状态分支使用明确的条件和代码块，避免复杂三元表达式与位运算。

原创代码与资源保留所有权利（ARR），详见 [LICENSE](LICENSE)。Gradle Wrapper、NeoForge、Minecraft 和 AnvilLib 等第三方软件沿用各自的许可证。
