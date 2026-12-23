package dev.anvilcraft.thermal;

import net.minecraft.resources.Identifier;

/// 默认温阶。相邻基础温阶的排序值相差 `100`，便于其他模组在两级之间插入新温阶。
public final class HeatTiers {
    /// 内置温阶和宿主扩展共用的表。
    public static final HeatTierRegistry REGISTRY = new HeatTierRegistry(id("normal"));
    /// 普通，材料不再计时。
    public static final HeatTier NORMAL = REGISTRY.normal();
    /// 高温。
    public static final HeatTier HEATED = REGISTRY.register(id("heated"), 100);
    /// 红热。
    public static final HeatTier REDHOT = REGISTRY.register(id("redhot"), 200);
    /// 炽热。
    public static final HeatTier GLOWING = REGISTRY.register(id("glowing"), 300);
    /// 白炽。
    public static final HeatTier INCANDESCENT = REGISTRY.register(id("incandescent"), 400);
    /// 超温。
    public static final HeatTier OVERHEATED = REGISTRY.register(id("overheated"), 500);

    private HeatTiers() {
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("anvilthermal", path);
    }
}
