package dev.anvilcraft.thermaltest;

import dev.anvilcraft.thermal.Heat;
import dev.anvilcraft.thermal.HeatCurve;
import dev.anvilcraft.thermal.HeatSource;
import dev.anvilcraft.thermal.HeatTier;
import dev.anvilcraft.thermal.ThermalRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.material.Fluids;

import java.util.Map;

/// 实验材料与生产参数集中放在模组内，其他宿主可直接使用自己的方块注册表。
final class LabRules {
    static final HeatCurve HEATER = HeatCurve.fixed(HeatTier.HEATED, 2);
    static final HeatCurve MIRRORS = new HeatCurve(Map.of(
        4, new Heat(HeatTier.HEATED, 80),
        12, new Heat(HeatTier.REDHOT, 80),
        32, new Heat(HeatTier.GLOWING, 80),
        64, new Heat(HeatTier.INCANDESCENT, 80)
    ));

    private LabRules() {
    }

    static ThermalRules create() {
        ThermalRules rules = new ThermalRules();
        rules.registerMaterial(AnvilThermalTest.id("tungsten"), Map.of(
            HeatTier.NORMAL, AnvilThermalTest.TUNGSTEN.get(),
            HeatTier.HEATED, AnvilThermalTest.HEATED_TUNGSTEN.get(),
            HeatTier.REDHOT, AnvilThermalTest.REDHOT_TUNGSTEN.get(),
            HeatTier.GLOWING, AnvilThermalTest.GLOWING_TUNGSTEN.get(),
            HeatTier.INCANDESCENT, AnvilThermalTest.INCANDESCENT_TUNGSTEN.get()
        ));
        rules.registerMaterial(AnvilThermalTest.id("netherite"), Map.of(
            HeatTier.NORMAL, Blocks.NETHERITE_BLOCK,
            HeatTier.HEATED, AnvilThermalTest.HEATED_NETHERITE.get(),
            HeatTier.REDHOT, AnvilThermalTest.REDHOT_NETHERITE.get(),
            HeatTier.GLOWING, AnvilThermalTest.GLOWING_NETHERITE.get(),
            HeatTier.INCANDESCENT, AnvilThermalTest.INCANDESCENT_NETHERITE.get()
        ));
        rules.registerMaterial(AnvilThermalTest.id("ember_metal"), Map.of(
            HeatTier.NORMAL, AnvilThermalTest.EMBER.get(),
            HeatTier.OVERHEATED, AnvilThermalTest.OVERHEATED_EMBER.get()
        ));
        rules.registerSource(HeatSource.constant(state -> state.is(AnvilThermalTest.EMBER), 4));
        hotSource(rules, HeatTier.HEATED, 4);
        hotSource(rules, HeatTier.REDHOT, 16);
        hotSource(rules, HeatTier.GLOWING, 64);
        hotSource(rules, HeatTier.INCANDESCENT, 256);
        hotSource(rules, HeatTier.OVERHEATED, 2048);
        rules.registerSource(new HeatSource(state -> state.is(Blocks.MAGMA_BLOCK), 2, 40, _ -> Blocks.NETHERRACK.defaultBlockState()));
        rules.registerSource(new HeatSource(CampfireBlock::isLitCampfire, 4, 40, state -> state.setValue(CampfireBlock.LIT, false)));
        rules.registerSource(new HeatSource(state -> state.getFluidState().isSourceOfType(Fluids.LAVA), 4, 40,
            _ -> Blocks.OBSIDIAN.defaultBlockState()));
        return rules;
    }

    private static void hotSource(ThermalRules rules, HeatTier tier, int power) {
        rules.registerSource(HeatSource.constant(state -> state.getBlock() instanceof HotMetalBlock hot && hot.tier() == tier, power));
    }
}


