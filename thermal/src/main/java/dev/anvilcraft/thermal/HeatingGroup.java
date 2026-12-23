package dev.anvilcraft.thermal;

import net.minecraft.core.BlockPos;

/// 同一曲线的远近两组输入必须分别越过阈值，才能合并为目标的实际热量。
record HeatingGroup(BlockPos target, HeatCurve curve, int loss) {
}
