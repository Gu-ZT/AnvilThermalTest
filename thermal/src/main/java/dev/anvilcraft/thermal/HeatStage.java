package dev.anvilcraft.thermal;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/// 在注册时绑定材料与温度，结算时无需遍历所有材料的全部形态。
record HeatStage(HeatLevels<Block> levels, HeatTier tier) {
    Heat read(ServerLevel level, BlockPos pos) {
        if (this.tier == HeatTier.NORMAL) {
            return Heat.NONE;
        }
        return new Heat(this.tier, storage(level, pos).remainingTicks());
    }

    void write(ServerLevel level, BlockPos pos, Heat next) {
        if (this.tier != next.tier()) {
            BlockState replacement = this.levels.form(next.tier()).orElseThrow().defaultBlockState();
            if (next.tier() == HeatTier.NORMAL) {
                replacement = storage(level, pos).cooledState(replacement);
            }
            if (!level.setBlockAndUpdate(pos, replacement) || !level.getBlockState(pos).is(replacement.getBlock())) {
                return;
            }
        }
        if (next.tier() != HeatTier.NORMAL) {
            storage(level, pos).setRemainingTicks(next.ticks());
        }
    }

    private static HeatStorage storage(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof HeatStorage storage) {
            return storage;
        }
        throw new IllegalStateException("热态方块实体必须实现 HeatStorage: " + level.getBlockState(pos) + " @ " + pos);
    }
}
