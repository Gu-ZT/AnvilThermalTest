package dev.anvilcraft.thermaltest;

import dev.anvilcraft.thermal.ThermalCycle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

final class MachineBlock extends Block implements EntityBlock {
    MachineBlock(Properties properties, boolean lit) {
        super(properties.strength(1).lightLevel(MachineBlock::light));
        this.registerDefaultState(this.defaultBlockState().setValue(BlockStateProperties.LIT, lit));
    }

    private static int light(BlockState state) {
        if (state.getValue(BlockStateProperties.LIT)) {
            return 10;
        }
        return 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.LIT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MachineEntity(AnvilThermalTest.MACHINE.get(), pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel server) || type != AnvilThermalTest.MACHINE.get()) {
            return null;
        }
        return (tickLevel, pos, blockState, entity) -> {
            if (ThermalCycle.due(server) && entity instanceof MachineEntity machine) {
                machine.submit(server.getData(AnvilThermalTest.CYCLE));
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof MachineEntity machine) {
            machine.interact(serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return state.is(AnvilThermalTest.COLLECTOR);
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (level.getBlockEntity(pos) instanceof MachineEntity machine) {
            return Math.ceilDiv(machine.output().power() * 15, MachineEntity.CAPACITY);
        }
        return 0;
    }
}

