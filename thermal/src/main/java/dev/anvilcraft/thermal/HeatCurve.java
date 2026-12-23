package dev.anvilcraft.thermal;

import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/// 把同类热源的合计强度映射为一份输入。每种生产者应复用自己的曲线实例，
/// 以便将同一目标、同一衰减距离上的强度合并后再查表。
public final class HeatCurve {
    private final HeatTierRegistry registry;
    private final NavigableMap<Integer, Heat> thresholds;

    /// 用包含下界的阈值构造曲线。例如键为 `4` 和 `12` 时，强度 `4..11` 均命中第一档。
    ///
    /// @param thresholds 正整数下界到输入的映射，构造时复制
    /// @throws IllegalArgumentException 映射为空、包含非正下界或混用多张温阶表时抛出
    public HeatCurve(Map<Integer, Heat> thresholds) {
        this.thresholds = new TreeMap<>(Map.copyOf(thresholds));
        if (this.thresholds.isEmpty() || this.thresholds.firstKey() <= 0) {
            throw new IllegalArgumentException("加热曲线需要至少一个正整数阈值");
        }
        this.registry = this.thresholds.firstEntry().getValue().tier().registry();
        this.thresholds.values().forEach(heat -> this.registry.check(heat.tier()));
    }

    /// 构造强度达到 `1` 后输出固定的曲线，适用于普通加热器。
    ///
    /// @param tier 加热能力
    /// @param ticks 每轮增加的游戏刻数
    /// @return 独立的热源曲线
    public static HeatCurve fixed(HeatTier tier, int ticks) {
        return new HeatCurve(Map.of(1, new Heat(tier, ticks)));
    }

    /// 返回从阈值推断出的温阶表。所有档位必须属于同一张表。
    ///
    /// @return 衰减使用的温阶注册表
    public HeatTierRegistry registry() {
        return this.registry;
    }

    /// 先按强度选档，再按距离降低温度等级。低于最低阈值或衰减到普通及以下时不提供热量。
    ///
    /// @param strength 合计强度
    /// @param loss 衰减级数
    /// @return 该组热源的输入
    /// @throws IllegalArgumentException 强度或衰减为负时抛出
    public Heat sample(int strength, int loss) {
        if (strength < 0 || loss < 0) {
            throw new IllegalArgumentException("强度和衰减不能为负数");
        }
        var threshold = this.thresholds.floorEntry(strength);
        if (threshold == null) {
            return this.registry.none();
        }
        Heat heat = threshold.getValue();
        if (loss == 0 && !heat.tier().isNormal()) {
            return heat;
        }
        var tier = this.registry.lower(heat.tier(), loss);
        if (tier.isEmpty() || tier.get().isNormal()) {
            return this.registry.none();
        }
        return new Heat(tier.get(), heat.ticks());
    }
}
