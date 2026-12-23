# AnvilThermalTest

AnvilThermalTest 是面向 Minecraft `26.4.1` 的热能系统实验仓库。`thermal` 只包含热能库代码，`test` 是可独立启动的 NeoForge 客户端测试模组，提供高温金属方块、加热器、定日镜、热能收集器和热能探针。

热能库把温度等级、储热时间、热源曲线、材料形态、周期结算和集热器范围互斥分开。宿主只需要为方块实体实现 `HeatStorage`，使用 `ThermalRules` 登记材料和热源，再在维度 tick 中通过 `ThermalCycle` 提交设备输入。测试模组使用 AnvilLib 的 Registrum 注册对象，使用 Network 模块注册探针包，使用 RPC 模块发送机器读数。

## 构建与测试

项目使用 JDK 25、Gradle Wrapper `9.7.1`、NeoForge `26.4.1.3-beta` 和 AnvilLib `2.0.1+snapshot.764`。在 Windows 中执行以下命令：

- `./gradlew.bat build --offline`：编译两个模块并运行单元测试。
- `./gradlew.bat :test:runData --offline`：验证 NeoForge 数据生成和 Registrum 注册。
- `./gradlew.bat :test:runGameTestServer --offline`：运行热能方块、热源转化、集热器互斥和存档恢复测试。
- `./gradlew.bat :test:runClient`：启动 `test/run-26.4.1/` 客户端实验环境。

进入客户端后，在创造模式执行 `/function anvilthermaltest:kit` 领取实验物品，执行 `/function anvilthermaltest:demo` 生成小型实验场。热能探针右击读取温度、剩余时间、比较器信号和集热器功率；创造模式潜行右击可以直接向目标方块施加热脉冲。

## 代码规范

Java 源码遵循 AnvilCraft `26.1` 分支的 `style.xml`。热能库公开类型和公开方法使用 Markdown Javadoc；实现类型均放在独立源文件中，状态分支使用明确的条件和代码块，避免复杂三元表达式与位运算。

原创代码与资源保留所有权利（ARR），详见 [LICENSE](LICENSE)。Gradle Wrapper、NeoForge、Minecraft 和 AnvilLib 等第三方软件沿用各自的许可证。
