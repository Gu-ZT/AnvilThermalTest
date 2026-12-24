package dev.anvilcraft.thermaltest;

import com.google.common.base.Suppliers;
import dev.anvilcraft.lib.v2.network.register.NetworkRegistrar;
import dev.anvilcraft.lib.v2.registrum.Registrum;
import dev.anvilcraft.lib.v2.registrum.util.entry.BlockEntityEntry;
import dev.anvilcraft.lib.v2.registrum.util.entry.BlockEntry;
import dev.anvilcraft.lib.v2.registrum.util.entry.ItemEntry;
import dev.anvilcraft.lib.v2.registrum.util.entry.data.AttachmentEntry;
import dev.anvilcraft.thermal.HeatTier;
import dev.anvilcraft.thermal.HeatTiers;
import dev.anvilcraft.thermal.ThermalCycle;
import dev.anvilcraft.thermal.ThermalRules;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.function.Supplier;

/// 在测试模组中绑定方块、铁砧库与维度生命周期，热能库不依赖此入口。
@Mod(AnvilThermalTest.ID)
public final class AnvilThermalTest {
    /// 模组命名空间标识。
    public static final String ID = "anvilthermaltest";
    private static final Registrum REGISTRUM = Registrum.create(ID).defaultCreativeTab(CreativeModeTabs.REDSTONE_BLOCKS);
    static final HeatTier BLUE_HOT = HeatTiers.REGISTRY.register(id("blue_hot"), 450);
    static final BlockEntry<Block> TUNGSTEN = metal("tungsten_block");
    static final BlockEntry<Block> EMBER = metal("ember_metal_block");
    static final BlockEntry<HotMetalBlock> HEATED_TUNGSTEN = hot("heated_tungsten_block", HeatTiers.HEATED);
    static final BlockEntry<HotMetalBlock> REDHOT_TUNGSTEN = hot("redhot_tungsten_block", HeatTiers.REDHOT);
    static final BlockEntry<HotMetalBlock> GLOWING_TUNGSTEN = hot("glowing_tungsten_block", HeatTiers.GLOWING);
    static final BlockEntry<HotMetalBlock> INCANDESCENT_TUNGSTEN = hot("incandescent_tungsten_block", HeatTiers.INCANDESCENT);
    static final BlockEntry<HotMetalBlock> BLUE_HOT_TUNGSTEN = hot("blue_hot_tungsten_block", BLUE_HOT);
    static final BlockEntry<HotMetalBlock> HEATED_NETHERITE = hot("heated_netherite_block", HeatTiers.HEATED);
    static final BlockEntry<HotMetalBlock> REDHOT_NETHERITE = hot("redhot_netherite_block", HeatTiers.REDHOT);
    static final BlockEntry<HotMetalBlock> GLOWING_NETHERITE = hot("glowing_netherite_block", HeatTiers.GLOWING);
    static final BlockEntry<HotMetalBlock> INCANDESCENT_NETHERITE = hot("incandescent_netherite_block", HeatTiers.INCANDESCENT);
    static final BlockEntry<HotMetalBlock> OVERHEATED_EMBER = hot("overheated_ember_metal_block", HeatTiers.OVERHEATED);
    static final BlockEntityEntry<HotMetalEntity> HOT_METAL = REGISTRUM.blockEntity("hot_metal", HotMetalEntity::new)
        .validBlocks(HEATED_TUNGSTEN, REDHOT_TUNGSTEN, GLOWING_TUNGSTEN, INCANDESCENT_TUNGSTEN, BLUE_HOT_TUNGSTEN,
            HEATED_NETHERITE, REDHOT_NETHERITE, GLOWING_NETHERITE, INCANDESCENT_NETHERITE, OVERHEATED_EMBER)
        .register();
    static final BlockEntry<MachineBlock> HEATER = machine("heater", true);
    static final BlockEntry<MachineBlock> HELIOSTAT = machine("heliostat", true);
    static final BlockEntry<MachineBlock> COLLECTOR = machine("heat_collector", false);
    static final BlockEntityEntry<MachineEntity> MACHINE = REGISTRUM.blockEntity("machine", MachineEntity::new)
        .validBlocks(HEATER, HELIOSTAT, COLLECTOR).register();
    static final Supplier<ThermalRules> RULES = Suppliers.memoize(LabRules::create);
    static final AttachmentEntry<ThermalCycle> CYCLE = REGISTRUM.attachment("cycle", () -> new ThermalCycle(RULES.get())).register();
    static final ItemEntry<ThermalProbe> PROBE = REGISTRUM.item("thermal_probe", ThermalProbe::new).register();

    /// 注册模组生命周期事件、网络包、维度结算监听与 GameTest。
    ///
    /// @param bus 模组事件总线
    public AnvilThermalTest(IEventBus bus) {
        bus.addListener((FMLLoadCompleteEvent event) -> event.enqueueWork(HeatTiers.REGISTRY::freeze));
        bus.addListener((RegisterPayloadHandlersEvent event) -> NetworkRegistrar.register(event.registrar("2"), ID));
        NeoForge.EVENT_BUS.addListener(AnvilThermalTest::finish);
        ThermalGameTests.register(REGISTRUM, bus);
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    private static BlockEntry<Block> metal(String name) {
        return REGISTRUM.block(name, properties -> new Block(properties.strength(1))).simpleItem().register();
    }

    private static BlockEntry<HotMetalBlock> hot(String name, HeatTier tier) {
        return REGISTRUM.block(name, properties -> new HotMetalBlock(properties, tier, LabRules.HOT_METALS.get(tier)))
            .simpleItem().register();
    }

    private static BlockEntry<MachineBlock> machine(String name, boolean lit) {
        return REGISTRUM.block(name, properties -> new MachineBlock(properties, lit)).simpleItem().register();
    }

    private static void finish(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && ThermalCycle.due(level)) {
            ThermalCycle cycle = level.getExistingDataOrNull(CYCLE);
            if (cycle != null) {
                cycle.finish(level);
            }
        }
    }
}
