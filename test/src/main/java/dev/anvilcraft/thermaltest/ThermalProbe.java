package dev.anvilcraft.thermaltest;

import dev.anvilcraft.lib.v2.network.util.BoolAndInt;
import dev.anvilcraft.thermal.Heat;
import dev.anvilcraft.thermal.HeatOutput;
import dev.anvilcraft.thermal.HeatTiers;
import dev.anvilcraft.thermal.ThermalRules;
import dev.anvilcraft.thermaltest.network.ProbePacket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

final class ThermalProbe extends Item {
    ThermalProbe(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = context.getClickedPos();
        ThermalRules rules = AnvilThermalTest.RULES.get();
        if (player.isShiftKeyDown()) {
            if (!player.isCreative()) {
                return InteractionResult.SUCCESS;
            }
            BlockState before = level.getBlockState(pos);
            if (before.is(AnvilThermalTest.EMBER) || before.is(AnvilThermalTest.OVERHEATED_EMBER)) {
                rules.pulse(level, pos, new Heat(HeatTiers.OVERHEATED, 400));
            } else if (before.is(AnvilThermalTest.INCANDESCENT_TUNGSTEN) || before.is(AnvilThermalTest.BLUE_HOT_TUNGSTEN)) {
                rules.pulse(level, pos, new Heat(AnvilThermalTest.BLUE_HOT, 400));
            } else {
                rules.pulse(level, pos, new Heat(HeatTiers.REDHOT, 200));
            }
        }
        Heat heat = rules.read(level, pos).orElse(Heat.NONE);
        HeatOutput output = new HeatOutput(rules.power(level.getBlockState(pos)), false);
        if (level.getBlockEntity(pos) instanceof MachineEntity machine) {
            output = machine.output();
        }
        var packet = new ProbePacket(heat.tier(), heat.ticks(), new BoolAndInt(output.blocked(), output.power()));
        PacketDistributor.sendToPlayer(player, packet);
        return InteractionResult.SUCCESS;
    }
}
