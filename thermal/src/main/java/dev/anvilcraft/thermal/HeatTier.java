package dev.anvilcraft.thermal;

import net.minecraft.resources.Identifier;

/// 一个不可变的温阶。通过 [HeatTierRegistry#register] 注册，每张表内同一标识符只对应一个实例。
/// 排序值只决定温度高低，不代表衰减距离，也不用于存档或网络传输。
public final class HeatTier implements Comparable<HeatTier> {
    private final HeatTierRegistry registry;
    private final Identifier id;
    private final int order;

    HeatTier(HeatTierRegistry registry, Identifier id, int order) {
        this.registry = registry;
        this.id = id;
        this.order = order;
    }

    /// 返回定义此温阶及其相邻温阶的注册表。
    ///
    /// @return 所属注册表
    public HeatTierRegistry registry() {
        return this.registry;
    }

    /// 返回持久化和网络传输使用的稳定标识符。
    ///
    /// @return 带命名空间的温阶标识符
    public Identifier id() {
        return this.id;
    }

    /// 返回显式排序值，数值越大表示温度越高。
    ///
    /// @return 普通温阶为 `0`，其他温阶为正数
    public int order() {
        return this.order;
    }

    /// 判断此温阶是否表示材料的冷态。
    ///
    /// @return 此温阶是所属表的普通温阶时为 `true`
    public boolean isNormal() {
        return this == this.registry.normal();
    }

    /// 比较同一张注册表中两个温阶的温度。
    ///
    /// @param other 另一温阶
    /// @return 负数表示更冷，正数表示更热，零表示同一温阶
    /// @throws IllegalArgumentException 两个温阶来自不同注册表时抛出
    @Override
    public int compareTo(HeatTier other) {
        this.registry.check(other);
        return Integer.compare(this.order, other.order);
    }

    /// 返回适用于日志的完整标识符。
    ///
    /// @return `命名空间:路径`
    @Override
    public String toString() {
        return this.id.toString();
    }
}
