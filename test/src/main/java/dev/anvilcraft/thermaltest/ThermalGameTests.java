package dev.anvilcraft.thermaltest;

import dev.anvilcraft.lib.v2.registrum.Registrum;
import dev.anvilcraft.thermal.Heat;
import dev.anvilcraft.thermal.HeatOutput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

import java.util.Map;
import java.util.function.Consumer;

/// 在真实服务端世界中验证热能方块、热源转化、集热互斥和实体存档。
final class ThermalGameTests {
    private ThermalGameTests() {
    }

    static void register(Registrum registrum, IEventBus bus) {
        Map<String, Consumer<GameTestHelper>> cases = Map.of(
            "heater_promotes_and_cools", ThermalGameTests::heaterPromotesAndCools,
            "heliostat_promotes_by_strength", ThermalGameTests::heliostatPromotesByStrength,
            "custom_tier_heats_and_cools", ThermalGameTests::customTierHeatsAndCools,
            "collector_consumes_sources", ThermalGameTests::collectorConsumesSources,
            "collector_overlap_blocks_both", ThermalGameTests::collectorOverlapBlocksBoth,
            "hot_metal_saves_duration", ThermalGameTests::hotMetalSavesDuration
        );
        cases.forEach((name, test) -> registrum.simple(name, Registries.TEST_FUNCTION, () -> test));
        bus.addListener((RegisterGameTestsEvent event) -> {
            var environment = event.registerEnvironment(AnvilThermalTest.id("thermal"));
            var data = new TestData<>(environment, AnvilThermalTest.id("empty"), 180, 0, true);
            cases.keySet().forEach(name -> {
                Identifier id = AnvilThermalTest.id(name);
                ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id);
                event.registerTest(id, new FunctionGameTestInstance(function, data));
            });
        });
    }

    /// 验证加热器可将钨块升温至高温态，停机后自然冷却回普通态。
    ///
    /// @param test GameTest 辅助上下文
    public static void heaterPromotesAndCools(GameTestHelper test) {
        BlockPos heater = new BlockPos(4, 2, 4);
        BlockPos target = heater.above();
        test.setBlock(heater, AnvilThermalTest.HEATER.get());
        test.setBlock(target, AnvilThermalTest.TUNGSTEN.get());
        test.runAfterDelay(25, () -> {
            test.assertBlockPresent(AnvilThermalTest.HEATED_TUNGSTEN.get(), target);
            test.assertTrue(test.getBlockEntity(target, HotMetalEntity.class).remainingTicks() > 0, "升温后没有储热时间");
            BlockPos absoluteHeater = test.absolutePos(heater);
            test.getLevel().setBlock(absoluteHeater,
                test.getLevel().getBlockState(absoluteHeater).setValue(BlockStateProperties.LIT, false), 3);
            test.runAfterDelay(25, () -> {
                test.assertBlockPresent(AnvilThermalTest.TUNGSTEN.get(), target);
                test.succeed();
            });
        });
    }

    /// 验证定日镜按强度档位将焦点钨块加热至炽热态。
    ///
    /// @param test GameTest 辅助上下文
    public static void heliostatPromotesByStrength(GameTestHelper test) {
        BlockPos heliostat = new BlockPos(4, 1, 4);
        BlockPos target = heliostat.above(3);
        test.setBlock(heliostat, AnvilThermalTest.HELIOSTAT.get());
        test.setBlock(target, AnvilThermalTest.TUNGSTEN.get());
        MachineEntity machine = test.getBlockEntity(heliostat, MachineEntity.class);
        machine.nextMode();
        machine.nextMode();
        test.runAfterDelay(25, () -> {
            test.assertBlockPresent(AnvilThermalTest.GLOWING_TUNGSTEN.get(), target);
            test.succeed();
        });
    }

    /// 验证自定义蓝热温阶在焦点加热、衰减加热、集热功率读取与停机冷却中的表现。
    ///
    /// @param test GameTest 辅助上下文
    public static void customTierHeatsAndCools(GameTestHelper test) {
        BlockPos heliostat = new BlockPos(4, 1, 4);
        BlockPos focus = heliostat.above(3);
        BlockPos edge = focus.below(2);
        test.setBlock(heliostat, AnvilThermalTest.HELIOSTAT.get());
        test.setBlock(focus, AnvilThermalTest.TUNGSTEN.get());
        test.setBlock(edge, AnvilThermalTest.TUNGSTEN.get());
        MachineEntity machine = test.getBlockEntity(heliostat, MachineEntity.class);
        for (int step = 0; step < 5; step++) {
            machine.nextMode();
        }
        test.startSequence()
            .thenWaitUntil(() -> test.assertBlockPresent(AnvilThermalTest.BLUE_HOT_TUNGSTEN.get(), focus))
            .thenExecute(() -> {
                test.assertBlockPresent(AnvilThermalTest.INCANDESCENT_TUNGSTEN.get(), edge);
                var rules = AnvilThermalTest.RULES.get();
                Heat reading = rules.read(test.getLevel(), test.absolutePos(focus)).orElseThrow();
                test.assertTrue(reading.tier() == AnvilThermalTest.BLUE_HOT, "未读到测试模组注册的蓝热温阶");
                test.assertTrue(rules.power(test.getBlockState(focus)) == 1024, "蓝热钨块集热功率错误");
                test.destroyBlock(heliostat);
            })
            .thenWaitUntil(() -> test.assertBlockPresent(AnvilThermalTest.INCANDESCENT_TUNGSTEN.get(), focus))
            .thenSucceed();
    }

    /// 验证集热器在岩浆块转化为下界岩当轮仍输出热量，下一轮转为空载。
    ///
    /// @param test GameTest 辅助上下文
    public static void collectorConsumesSources(GameTestHelper test) {
        BlockPos collector = new BlockPos(4, 2, 4);
        BlockPos magma = collector.north(2);
        test.setBlock(collector, AnvilThermalTest.COLLECTOR.get());
        test.setBlock(magma, Blocks.MAGMA_BLOCK);
        MachineEntity machine = test.getBlockEntity(collector, MachineEntity.class);
        // 转化与世界时钟对齐。岩浆块在变成下界岩的这一轮仍有输出，下一轮才会空载。
        test.startSequence()
            .thenWaitUntil(() -> test.assertBlockPresent(Blocks.NETHERRACK, magma))
            .thenExecute(() -> test.assertTrue(machine.output().power() == 2, "转化当轮未采集到岩浆块的热能"))
            .thenExecuteAfter(Heat.PERIOD, () -> test.assertTrue(machine.output().equals(HeatOutput.IDLE), "热源耗尽后集热器未空载"))
            .thenSucceed();
    }

    /// 验证工作范围重叠的两个集热器均进入停机状态。
    ///
    /// @param test GameTest 辅助上下文
    public static void collectorOverlapBlocksBoth(GameTestHelper test) {
        BlockPos first = new BlockPos(4, 2, 4);
        BlockPos second = first.east(4);
        test.setBlock(first, AnvilThermalTest.COLLECTOR.get());
        test.setBlock(second, AnvilThermalTest.COLLECTOR.get());
        test.runAfterDelay(25, () -> {
            test.assertTrue(test.getBlockEntity(first, MachineEntity.class).output().blocked(), "第一个重叠集热器未停机");
            test.assertTrue(test.getBlockEntity(second, MachineEntity.class).output().blocked(), "第二个重叠集热器未停机");
            test.succeed();
        });
    }

    /// 验证高温金属方块实体的剩余储热时间可经由存档序列化与反序列化恢复。
    ///
    /// @param test GameTest 辅助上下文
    public static void hotMetalSavesDuration(GameTestHelper test) {
        BlockPos target = new BlockPos(4, 2, 4);
        test.setBlock(target, AnvilThermalTest.HEATED_TUNGSTEN.get());
        HotMetalEntity metal = test.getBlockEntity(target, HotMetalEntity.class);
        metal.setRemainingTicks(777);
        var registries = test.getLevel().registryAccess();
        var tag = metal.saveWithoutMetadata(registries);
        test.destroyBlock(target);
        test.setBlock(target, AnvilThermalTest.HEATED_TUNGSTEN.get());
        HotMetalEntity restored = test.getBlockEntity(target, HotMetalEntity.class);
        restored.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
        test.assertTrue(restored.remainingTicks() == 777, "热能实体的持续时间未恢复");
        test.succeed();
    }
}
