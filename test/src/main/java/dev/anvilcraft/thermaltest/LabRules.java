package dev.anvilcraft.thermaltest;

import dev.anvilcraft.thermal.Heat;
import dev.anvilcraft.thermal.HeatCurve;
import dev.anvilcraft.thermal.HeatSource;
import dev.anvilcraft.thermal.HeatTier;
import dev.anvilcraft.thermal.HeatTiers;
import dev.anvilcraft.thermal.ThermalRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.material.Fluids;

import java.util.Map;

/// 实验材料与生产参数集中放在模组内，其他宿主可直接使用自己的方块注册表。
final class LabRules {
    static final Map<HeatTier, HotMetalProperties> HOT_METALS = Map.of(
        HeatTiers.HEATED, new HotMetalProperties(4, 0, 4),
        HeatTiers.REDHOT, new HotMetalProperties(8, 1, 16),
        HeatTiers.GLOWING, new HotMetalProperties(12, 2, 64),
        HeatTiers.INCANDESCENT, new HotMetalProperties(15, 4, 256),
        AnvilThermalTest.BLUE_HOT, new HotMetalProperties(15, 6, 1024),
        HeatTiers.OVERHEATED, new HotMetalProperties(15, 8, 2048)
    );
    static final HeatCurve HEATER = HeatCurve.fixed(HeatTiers.HEATED, 2);
    static final HeatCurve MIRRORS = new HeatCurve(Map.of(
        4, new Heat(HeatTiers.HEATED, 80),
        12, new Heat(HeatTiers.REDHOT, 80),
        32, new Heat(HeatTiers.GLOWING, 80),
        64, new Heat(HeatTiers.INCANDESCENT, 80),
        128, new Heat(AnvilThermalTest.BLUE_HOT, 80)
    ));

    private LabRules() {
    }

    static ThermalRules create() {
        ThermalRules rules = new ThermalRules();
        rules.registerMaterial(AnvilThermalTest.id("tungsten"), Map.of(
            HeatTiers.NORMAL, AnvilThermalTest.TUNGSTEN.get(),
            HeatTiers.HEATED, AnvilThermalTest.HEATED_TUNGSTEN.get(),
            HeatTiers.REDHOT, AnvilThermalTest.REDHOT_TUNGSTEN.get(),
            HeatTiers.GLOWING, AnvilThermalTest.GLOWING_TUNGSTEN.get(),
            HeatTiers.INCANDESCENT, AnvilThermalTest.INCANDESCENT_TUNGSTEN.get(),
            AnvilThermalTest.BLUE_HOT, AnvilThermalTest.BLUE_HOT_TUNGSTEN.get()
        ));
        rules.registerMaterial(AnvilThermalTest.id("netherite"), Map.of(
            HeatTiers.NORMAL, Blocks.NETHERITE_BLOCK,
            HeatTiers.HEATED, AnvilThermalTest.HEATED_NETHERITE.get(),
            HeatTiers.REDHOT, AnvilThermalTest.REDHOT_NETHERITE.get(),
            HeatTiers.GLOWING, AnvilThermalTest.GLOWING_NETHERITE.get(),
            HeatTiers.INCANDESCENT, AnvilThermalTest.INCANDESCENT_NETHERITE.get()
        ));
        rules.registerMaterial(AnvilThermalTest.id("ember_metal"), Map.of(
            HeatTiers.NORMAL, AnvilThermalTest.EMBER.get(),
            HeatTiers.OVERHEATED, AnvilThermalTest.OVERHEATED_EMBER.get()
        ));
        rules.registerSource(HeatSource.constant(state -> state.is(AnvilThermalTest.EMBER), 4));
        HOT_METALS.forEach((tier, properties) -> rules.registerSource(HeatSource.constant(
            state -> state.getBlock() instanceof HotMetalBlock hot && hot.tier() == tier, properties.power()
        )));
        rules.registerSource(new HeatSource(state -> state.is(Blocks.MAGMA_BLOCK), 2, 40, state -> Blocks.NETHERRACK.defaultBlockState()));
        rules.registerSource(new HeatSource(CampfireBlock::isLitCampfire, 4, 40, state -> state.setValue(CampfireBlock.LIT, false)));
        rules.registerSource(new HeatSource(state -> state.getFluidState().isSourceOfType(Fluids.LAVA), 4, 40,
            state -> Blocks.OBSIDIAN.defaultBlockState()));
        return rules;
    }
}
