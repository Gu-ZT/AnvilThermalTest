package dev.anvilcraft.thermal;

import net.minecraft.world.level.block.state.BlockState;

/// 热态方块实体的储热接口。方块本身决定温度等级，实体只需持久化剩余时间。
public interface HeatStorage {
    /// 读取当前等级的剩余时间。
    ///
    /// @return `0` 到 [Heat#MAX_TICKS] 之间的游戏刻数
    int remainingTicks();

    /// 在服务端写入时间。实现方负责标记存档变更并通知比较器。
    ///
    /// @param ticks 已限制在有效范围内的游戏刻数
    void setRemainingTicks(int ticks);

    /// 在完全冷却时选择最终的普通形态，允许材料发生不可逆转化。
    ///
    /// @param normal 该材料登记的普通方块状态
    /// @return 实际放置的冷态方块状态
    default BlockState cooledState(BlockState normal) {
        return normal;
    }
}
