package dev.anvilcraft.thermal;

import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;

/// 一种材料在各温度等级下的形态。等级可以不连续，例如余烬金属只有普通和超温两档。
///
/// @param <T> 形态的表示类型，方块接入时使用 `Block`
public final class HeatLevels<T> {
    private final Heat none;
    private final NavigableMap<HeatTier, T> forms;
    private final Map<T, HeatTier> tiers = new HashMap<>();

    /// 建立双向索引，保证每个形态只能反查出一个温度等级。
    ///
    /// @param forms 至少包含普通和一个高温形态的映射
    /// @throws IllegalArgumentException 缺少普通形态、高温形态、形态重复或混用多张温阶表时抛出
    public HeatLevels(Map<HeatTier, T> forms) {
        this.forms = new TreeMap<>(Map.copyOf(forms));
        if (this.forms.size() < 2 || !this.forms.firstKey().isNormal()) {
            throw new IllegalArgumentException("材料必须包含普通形态和至少一个高温形态");
        }
        this.none = this.forms.firstKey().registry().none();
        this.forms.forEach((tier, form) -> {
            if (this.tiers.put(form, tier) != null) {
                throw new IllegalArgumentException("同一形态对应多个温度等级: " + form);
            }
        });
    }

    /// 查询材料的指定形态，缺少中间等级时不会自动替换为相邻等级。
    ///
    /// @param tier 目标温度等级
    /// @return 已登记的形态，或空值
    public Optional<T> form(HeatTier tier) {
        return Optional.ofNullable(this.forms.get(tier));
    }

    /// 反查一个形态的温度等级。
    ///
    /// @param form 待识别的形态
    /// @return 该材料对应的等级，其他材料返回空值
    public Optional<HeatTier> tier(T form) {
        return Optional.ofNullable(this.tiers.get(form));
    }

    /// 按该材料支持的温度等级向下查找。
    ///
    /// @param tier 起始等级
    /// @return 严格低于起点的最高等级，到达普通后返回空值
    public Optional<HeatTier> previous(HeatTier tier) {
        return Optional.ofNullable(this.forms.lowerKey(tier));
    }

    /// 按该材料支持的温度等级向上查找。
    ///
    /// @param tier 起始等级
    /// @return 严格高于起点的最低等级，到达上限后返回空值
    public Optional<HeatTier> next(HeatTier tier) {
        return Optional.ofNullable(this.forms.higherKey(tier));
    }

    /// 施加一次独立热脉冲。升温时重置计时，同级时累加；低温或不可用的输入不改变已有储热。
    /// 此方法不推进时钟，适合配方或物品直接加热。
    ///
    /// @param current 当前读数
    /// @param input 本次加热输入
    /// @return 加热后的读数
    public Heat apply(Heat current, Heat input) {
        if (!this.accepts(current, input)) {
            return current;
        }
        return this.heated(current, input);
    }

    private boolean accepts(Heat current, Heat input) {
        if (!this.forms.containsKey(current.tier())) {
            throw new IllegalArgumentException("当前等级不属于此材料: " + current.tier());
        }
        return input.tier().compareTo(current.tier()) >= 0 && !input.tier().isNormal()
            && input.ticks() > 0 && this.forms.containsKey(input.tier());
    }

    private Heat heated(Heat current, Heat input) {
        if (current.tier() == input.tier()) {
            return current.merge(input);
        }
        return input;
    }

    /// 结算一个周期。有效加热期间暂停散热，即使读数已到上限；否则消耗一秒，
    /// 耗尽时只回退一个已登记的等级，仍为热态时获得十秒余热。
    ///
    /// @param current 周期开始时的读数
    /// @param input 同一目标的合并输入，无热源时传对应注册表的 [HeatTierRegistry#none()]
    /// @return 本轮结束时的读数
    public Heat advance(Heat current, Heat input) {
        if (this.accepts(current, input)) {
            return this.heated(current, input);
        }
        if (current.tier().isNormal()) {
            return this.none;
        }
        if (current.ticks() > Heat.PERIOD) {
            return new Heat(current.tier(), current.ticks() - Heat.PERIOD);
        }
        HeatTier lower = this.forms.lowerKey(current.tier());
        if (lower.isNormal()) {
            return this.none;
        }
        return new Heat(lower, 10 * Heat.PERIOD);
    }
}
