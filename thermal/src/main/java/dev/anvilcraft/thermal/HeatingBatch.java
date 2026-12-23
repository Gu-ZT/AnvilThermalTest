package dev.anvilcraft.thermal;

import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/// 每轮只对一个目标执行一次温度转换，避免方块实体的遍历顺序影响结果。
final class HeatingBatch {
    private final Map<HeatingGroup, Integer> strengths = new HashMap<>();
    private Map<BlockPos, Heat> targets = new LinkedHashMap<>();

    void track(BlockPos pos) {
        this.targets.putIfAbsent(pos.immutable(), Heat.NONE);
    }

    void emit(BlockPos target, HeatCurve curve, int strength, int loss) {
        if (strength < 0 || loss < 0) {
            throw new IllegalArgumentException("强度和衰减不能为负数");
        }
        if (strength > 0) {
            var group = new HeatingGroup(target.immutable(), curve, loss);
            this.strengths.merge(group, strength, Math::addExact);
        }
    }

    Map<BlockPos, Heat> resolve() {
        this.strengths.forEach((group, strength) -> {
            Heat heat = group.curve().sample(strength, group.loss());
            this.targets.merge(group.target(), heat, Heat::merge);
        });
        this.strengths.clear();
        Map<BlockPos, Heat> result = this.targets;
        this.targets = new LinkedHashMap<>();
        return result;
    }
}
