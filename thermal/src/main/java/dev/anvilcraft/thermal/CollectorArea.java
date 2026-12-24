package dev.anvilcraft.thermal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

record CollectorArea(BlockPos center, int radius, int capacity, Consumer<HeatOutput> receiver) {
    CollectorArea {
        center = center.immutable();
        if (radius < 0 || capacity <= 0) {
            throw new IllegalArgumentException("集热器半径不能为负且容量必须为正");
        }
    }

    private BlockPos corner(int offset) {
        return this.center.offset(offset, offset, offset);
    }

    private boolean overlaps(CollectorArea other) {
        int reach = this.radius + other.radius;
        return Math.abs(this.center.getX() - other.center.getX()) <= reach
            && Math.abs(this.center.getY() - other.center.getY()) <= reach
            && Math.abs(this.center.getZ() - other.center.getZ()) <= reach;
    }

    // 先分区再检测相交。跨区的集热器参与每个覆盖区的判断，远处的集热器互不比较。
    static Set<BlockPos> conflicts(Collection<CollectorArea> areas) {
        Set<BlockPos> blocked = new HashSet<>();
        Map<SectionPos, List<CollectorArea>> sections = new HashMap<>();
        for (CollectorArea area : areas) {
            SectionPos min = SectionPos.of(area.corner(-area.radius));
            SectionPos max = SectionPos.of(area.corner(area.radius));
            SectionPos.betweenClosedStream(min.x(), min.y(), min.z(), max.x(), max.y(), max.z()).forEach(section -> {
                List<CollectorArea> neighbors = sections.computeIfAbsent(section, key -> new ArrayList<>());
                for (CollectorArea other : neighbors) {
                    if (area.overlaps(other)) {
                        blocked.add(area.center);
                        blocked.add(other.center);
                    }
                }
                neighbors.add(area);
            });
        }
        return blocked;
    }

    HeatOutput gather(ServerLevel level, ThermalRules rules) {
        int power = 0;
        for (BlockPos cursor : BlockPos.betweenClosed(this.corner(-this.radius), this.corner(this.radius))) {
            if (!level.isLoaded(cursor)) {
                continue;
            }
            BlockState state = level.getBlockState(cursor);
            HeatSource source = rules.source(state);
            if (source == null) {
                continue;
            }
            // 输出达到上限后仍须处理本轮到期的可消耗热源。
            power += Math.min(this.capacity - power, source.power());
            if (source.convertsAt(level.getGameTime())) {
                BlockState next = source.transform().apply(state);
                if (!next.equals(state)) {
                    level.setBlockAndUpdate(cursor.immutable(), next);
                }
            }
        }
        return new HeatOutput(power, false);
    }
}
