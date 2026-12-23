package dev.anvilcraft.thermal;

import java.util.Objects;

/// 一个加热输入或一份储热读数。合并输入时取最高等级，累加所有有效输入的时间。
///
/// @param tier 加热能力或当前温度等级
/// @param ticks 提供或剩余的游戏刻数
public record Heat(HeatTier tier, int ticks) {
    /// 每次结算代表的游戏刻数。
    public static final int PERIOD = 20;
    /// 单个温度等级最多储存 20 分钟。
    public static final int MAX_TICKS = 1200 * PERIOD;
    /// 默认注册表中的普通状态，也用作没有热源的输入。
    public static final Heat NONE = HeatTiers.REGISTRY.none();

    /// 限制时间上限，避免多个热源叠加后溢出。
    ///
    /// @param tier 温度等级
    /// @param ticks 非负游戏刻数
    /// @throws IllegalArgumentException 时间为负时抛出
    public Heat {
        Objects.requireNonNull(tier);
        if (ticks < 0) {
            throw new IllegalArgumentException("热量持续时间不能为负数");
        }
        ticks = Math.min(ticks, MAX_TICKS);
    }

    /// 合并同一次结算、同一目标上的两份输入。结果与热源遍历顺序无关。
    ///
    /// 两份热量必须来自同一温阶注册表，以免不同注册表的排序规则混合。
    ///
    /// @param other 另一份输入
    /// @return 最高等级和饱和累加后的时间
    /// @throws IllegalArgumentException 两份热量来自不同注册表时抛出
    public Heat merge(Heat other) {
        HeatTier strongest = this.tier;
        if (other.tier.compareTo(strongest) > 0) {
            strongest = other.tier;
        }
        return new Heat(strongest, this.ticks + other.ticks);
    }

    /// 返回比较器信号：没有余热为 `0`，满储热为 `15`，其余向上取整到 `1..14`。
    ///
    /// @return 信号强度
    public int signal() {
        if (this.ticks == MAX_TICKS) {
            return 15;
        }
        return Math.ceilDiv(14 * this.ticks, MAX_TICKS);
    }
}
