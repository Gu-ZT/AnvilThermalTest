package dev.anvilcraft.thermaltest;

import com.mojang.logging.LogUtils;
import dev.anvilcraft.thermal.Heat;
import dev.anvilcraft.thermal.HeatOutput;
import dev.anvilcraft.thermal.ThermalCycle;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/// 只在集成服务端的结算刻读机器，避免客户端渲染慢时漏掉岩浆块转化当轮的输出。
final class CollectorCheck {
    private static final Logger LOGGER = LogUtils.getLogger();
    private volatile @Nullable BlockPos center;
    private long convertedAt = -1;
    private volatile boolean sawIdle;
    private volatile boolean bothBlocked;

    void watch(BlockPos center) {
        this.center = center;
    }

    boolean sawIdle() {
        return this.sawIdle;
    }

    boolean bothBlocked() {
        return this.bothBlocked;
    }

    void tick(ServerTickEvent.Post event) {
        BlockPos pos = this.center;
        ServerLevel level = event.getServer().overworld();
        if (pos == null || this.bothBlocked || !ThermalCycle.due(level) || !(level.getBlockEntity(pos) instanceof MachineEntity first)) {
            return;
        }
        if (this.sawIdle) {
            if (level.getBlockEntity(pos.east(4)) instanceof MachineEntity second) {
                this.bothBlocked = first.output().equals(HeatOutput.BLOCKED) && second.output().equals(HeatOutput.BLOCKED);
            }
            return;
        }
        if (!level.getBlockState(pos.north(2)).is(Blocks.NETHERRACK)) {
            return;
        }
        if (this.convertedAt < 0) {
            if (!first.output().equals(new HeatOutput(2, false))) {
                throw new AssertionError("岩浆块转化当轮应输出 2 kW，实际为 " + first.output());
            }
            this.convertedAt = level.getGameTime();
            LOGGER.info("[ThermalTest] 岩浆块转化为下界岩，集热输出 2 kW，服务端刻 {}", this.convertedAt);
        } else if (level.getGameTime() == this.convertedAt + Heat.PERIOD) {
            if (!first.output().equals(HeatOutput.IDLE)) {
                throw new AssertionError("热源耗尽后应空载，实际为 " + first.output());
            }
            this.sawIdle = true;
            LOGGER.info("[ThermalTest] 集热器空载，服务端刻 {}", level.getGameTime());
        }
    }
}
