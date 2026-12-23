package dev.anvilcraft.thermaltest;

import dev.anvilcraft.thermal.HeatOutput;
import dev.anvilcraft.thermal.HeatTier;
import dev.anvilcraft.thermal.ThermalCycle;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/// 定日镜模拟器把不同数量的镜子集中在同一焦点，便于在小场地中观察强度阈值和垂直衰减。
final class MachineEntity extends BlockEntity {
    static final int CAPACITY = 8192;
    private static final int[] MIRRORS = {4, 12, 32, 64, 0};
    private int mode;
    private int outputTicks;
    private HeatOutput output = HeatOutput.IDLE;

    MachineEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    void submit(ThermalCycle cycle) {
        BlockState state = this.getBlockState();
        if (state.is(AnvilThermalTest.COLLECTOR)) {
            cycle.collect(this.worldPosition, 2, CAPACITY, this::accept);
        } else if (state.getValue(BlockStateProperties.LIT)) {
            if (state.is(AnvilThermalTest.HEATER)) {
                cycle.emit(this.worldPosition.above(), LabRules.HEATER, 1, 0);
            } else if (state.is(AnvilThermalTest.HELIOSTAT)) {
                BlockPos focus = this.worldPosition.above(3);
                for (int offset = -2; offset <= 2; offset++) {
                    int loss = Math.max(0, Math.abs(offset) - 1);
                    cycle.emit(focus.above(offset), LabRules.MIRRORS, MIRRORS[this.mode], loss);
                }
            }
        }
    }

    void interact(ServerPlayer player) {
        BlockState state = this.getBlockState();
        if (state.is(AnvilThermalTest.HEATER)) {
            boolean enabled = !state.getValue(BlockStateProperties.LIT);
            this.setLit(enabled);
            String key = "heater_off";
            if (enabled) {
                key = "heater_on";
            }
            MachineReadout.send(player, key, 0);
        } else if (state.is(AnvilThermalTest.HELIOSTAT)) {
            this.nextMode();
            MachineReadout.send(player, "mirrors", MIRRORS[this.mode]);
        } else if (this.output.blocked()) {
            MachineReadout.send(player, "blocked", 0);
        } else {
            MachineReadout.send(player, "output", this.output.power());
        }
    }

    void nextMode() {
        this.mode = (this.mode + 1) % MIRRORS.length;
        this.setLit(MIRRORS[this.mode] != 0);
        this.setChanged();
    }

    HeatOutput output() {
        return this.output;
    }

    private void accept(HeatOutput reading) {
        if (!this.isRemoved() && !reading.equals(this.output)) {
            this.output = reading;
            this.setLit(reading.power() > 0);
            this.setChanged();
        }
    }

    private void setLit(boolean enabled) {
        BlockState state = this.getBlockState();
        if (this.level instanceof ServerLevel server && state.getValue(BlockStateProperties.LIT) != enabled) {
            server.setBlock(this.worldPosition, state.setValue(BlockStateProperties.LIT, enabled), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("mode", this.mode);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.mode = Math.clamp(input.getIntOr("mode", 0), 0, MIRRORS.length - 1);
    }
}



