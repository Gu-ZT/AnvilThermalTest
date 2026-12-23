package dev.anvilcraft.thermal;

/// 集热器单轮结果。输出为零也可能只是附近没有热源，可通过 `blocked` 区分原因。
///
/// @param power 限制在集热器容量内的实际输出
/// @param blocked 是否因工作区域与其他集热器相交而停机
public record HeatOutput(int power, boolean blocked) {
    /// 没有热源时的初始读数。
    public static final HeatOutput IDLE = new HeatOutput(0, false);
    /// 范围相交的所有集热器都停止工作。
    public static final HeatOutput BLOCKED = new HeatOutput(0, true);

    /// 禁止负功率和停机时的非零输出。
    ///
    /// @throws IllegalArgumentException 读数与工作状态不符时抛出
    public HeatOutput {
        if (power < 0 || (blocked && power != 0)) {
            throw new IllegalArgumentException("集热器输出与工作状态不符");
        }
    }
}
