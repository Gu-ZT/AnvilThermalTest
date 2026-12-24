package dev.anvilcraft.thermaltest;

import dev.anvilcraft.thermal.HeatTier;
import dev.anvilcraft.thermal.ThermalCycle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

final class HotMetalBlock extends Block implements EntityBlock {
    private final HeatTier tier;
    private final int damage;

    HotMetalBlock(Properties properties, HeatTier tier, HotMetalProperties heat) {
        super(properties.strength(1).lightLevel(state -> heat.light()));
        this.tier = tier;
        this.damage = heat.damage();
    }

    HeatTier tier() {
        return this.tier;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Player player = context.getPlayer();
        if (player != null && player.isCreative()) {
            return super.getStateForPlacement(context);
        }
        return AnvilThermalTest.RULES.get().previous(this)
            .map(Block::defaultBlockState)
            .orElse(super.getStateForPlacement(context));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HotMetalEntity(AnvilThermalTest.HOT_METAL.get(), pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel server) || type != AnvilThermalTest.HOT_METAL.get()) {
            return null;
        }
        return (tickLevel, pos, blockState, entity) -> {
            if (ThermalCycle.due(server)) {
                server.getData(AnvilThermalTest.CYCLE).track(pos);
            }
        };
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel && placer instanceof Player player && player.isCreative()
            && level.getBlockEntity(pos) instanceof HotMetalEntity metal) {
            metal.setRemainingTicks(1200);
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (level.getBlockEntity(pos) instanceof HotMetalEntity metal) {
            return metal.signal();
        }
        return 0;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (this.damage > 0 && level instanceof ServerLevel server && entity instanceof LivingEntity && !entity.isSteppingCarefully()) {
            entity.hurtServer(server, server.damageSources().hotFloor(), this.damage);
        }
        super.stepOn(level, pos, state, entity);
    }
}
