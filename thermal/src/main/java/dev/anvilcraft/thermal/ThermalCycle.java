package dev.anvilcraft.thermal;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/// 单个服务端维度的热能结算队列。宿主在 [#due(ServerLevel)] 为真时提交正在模拟的设备，
/// 在该维度刻末调用 [#finish(ServerLevel)]。队列只保留本轮输入，不需要持久化或扫描区块。
public final class ThermalCycle {
    private final ThermalRules rules;
    private final HeatingBatch heating;
    private final Map<BlockPos, CollectorArea> collectors = new LinkedHashMap<>();

    /// 为一个维度创建队列。建议用非持久化的世界附件管理生命周期。
    ///
    /// @param rules 已注册好材料和热源的规则表
    public ThermalCycle(ThermalRules rules) {
        this.rules = rules;
        this.heating = new HeatingBatch(rules.registry());
    }

    /// 判断当前是否为结算刻。世界冻结时停止结算，单步推进按实际模拟刻计算。
    ///
    /// @param level 服务端维度
    /// @return 当前刻是否应提交设备并结算
    public static boolean due(ServerLevel level) {
        return level.tickRateManager().runsNormally() && level.getGameTime() % Heat.PERIOD == 0;
    }

    /// 登记需要自然冷却的热态方块。相同位置的重复登记不会加速散热。
    ///
    /// @param pos 热态方块坐标
    public void track(BlockPos pos) {
        this.heating.track(pos);
    }

    /// 提交生产者对单个目标的贡献。一个生产者可以影响多个坐标，每个坐标可以有不同的衰减。
    ///
    /// @param target 加热目标坐标
    /// @param curve 同类生产者共享的曲线实例，必须与规则表使用同一张温阶表
    /// @param strength 贡献的非负强度
    /// @param loss 查表后衰减的非负等级数
    public void emit(BlockPos target, HeatCurve curve, int strength, int loss) {
        this.heating.emit(target, curve, strength, loss);
    }

    /// 登记一个集热器。相交的闭合立方体会使双方停机，其他集热器在本轮温度变化后采样。
    ///
    /// @param center 集热器坐标，同一坐标只保留最后一次登记
    /// @param radius 以方块为单位的非负半径
    /// @param capacity 单轮最大输出，必须为正
    /// @param receiver 接收本轮结果的回调，停机和空载也会收到结果
    public void collect(BlockPos center, int radius, int capacity, Consumer<HeatOutput> receiver) {
        var area = new CollectorArea(center, radius, capacity, receiver);
        this.collectors.put(area.center(), area);
    }

    /// 消耗当前队列。先结算所有加热目标，再计算集热冲突并回传输出；跳过已卸载的坐标。
    ///
    /// @param level 提交输入时所在的服务端维度
    public void finish(ServerLevel level) {
        var areas = List.copyOf(this.collectors.values());
        this.collectors.clear();
        this.heating.resolve().forEach((pos, input) -> this.rules.advance(level, pos, input));
        Set<BlockPos> blocked = CollectorArea.conflicts(areas);
        for (CollectorArea area : areas) {
            if (!level.isLoaded(area.center())) {
                continue;
            }
            if (blocked.contains(area.center())) {
                area.receiver().accept(HeatOutput.BLOCKED);
            } else {
                area.receiver().accept(area.gather(level, this.rules));
            }
        }
    }
}
