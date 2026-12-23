package dev.anvilcraft.thermaltest;

import dev.anvilcraft.thermal.Heat;
import dev.anvilcraft.thermal.HeatStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

final class HotMetalEntity extends BlockEntity implements HeatStorage {
    private int remaining = 200;

    HotMetalEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public int remainingTicks() {
        return this.remaining;
    }

    @Override
    public void setRemainingTicks(int ticks) {
        if (this.remaining != ticks) {
            this.remaining = ticks;
            this.setChanged();
        }
    }

    int signal() {
        var block = (HotMetalBlock) this.getBlockState().getBlock();
        return new Heat(block.tier(), this.remaining).signal();
    }

    @Override
    public BlockState cooledState(BlockState normal) {
        if (normal.is(AnvilThermalTest.EMBER) && this.level != null && this.level.getRandom().nextFloat() < 0.05f) {
            return Blocks.NETHERITE_BLOCK.defaultBlockState();
        }
        return normal;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("duration", this.remaining);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.remaining = Math.clamp(input.getIntOr("duration", 200), 0, Heat.MAX_TICKS);
    }
}


