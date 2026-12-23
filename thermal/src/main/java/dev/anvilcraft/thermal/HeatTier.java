package dev.anvilcraft.thermal;

/// 按温度递增的六个等级。某种材料可以只支持其中一部分，降温时按材料的实际等级回退。
public enum HeatTier {
    /// 普通，材料不再计时。
    NORMAL,
    /// 高温。
    HEATED,
    /// 红热。
    REDHOT,
    /// 炽热。
    GLOWING,
    /// 白炽。
    INCANDESCENT,
    /// 超温，只有显式登记了此级的材料才能达到。
    OVERHEATED
}
