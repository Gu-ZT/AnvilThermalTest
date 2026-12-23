package dev.anvilcraft.thermal;

import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/// 可被集热器读取的热源。转化周期与世界时间对齐，只有本轮被有效集热器覆盖时才会转化。
///
/// @param matches 匹配方块、标签或方块属性的条件
/// @param power 单轮提供的功率
/// @param interval 转化周期，单位为游戏刻，`0` 表示永久热源
/// @param transform 转化后的状态，可保留原方块的朝向等属性
public record HeatSource(Predicate<BlockState> matches, int power, int interval, UnaryOperator<BlockState> transform) {
    /// 校验功率和转化周期，避免转化周期与热能结算周期错开。
    ///
    /// @throws IllegalArgumentException 功率非正或周期不是非负整倍结算周期时抛出
    public HeatSource {
        Objects.requireNonNull(matches);
        Objects.requireNonNull(transform);
        if (power <= 0 || interval < 0 || interval % Heat.PERIOD != 0) {
            throw new IllegalArgumentException("热源功率必须为正，转化周期必须为非负的整倍结算周期");
        }
    }

    /// 创建只提供功率、不消耗方块的热源。
    ///
    /// @param matches 匹配条件
    /// @param power 单轮功率
    /// @return 永久热源
    public static HeatSource constant(Predicate<BlockState> matches, int power) {
        return new HeatSource(matches, power, 0, UnaryOperator.identity());
    }

    boolean convertsAt(long time) {
        return this.interval > 0 && time % this.interval == 0;
    }
}
