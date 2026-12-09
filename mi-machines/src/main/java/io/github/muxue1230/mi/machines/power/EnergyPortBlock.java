package io.github.muxue1230.mi.machines.power;

import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.energy.VoltageTier;
import io.github.muxue1230.mi.api.multiblock.PortRole;
import io.github.muxue1230.mi.api.multiblock.PortType;
import io.github.muxue1230.mi.logistics.port.PortBlock;
import org.jetbrains.annotations.Nullable;

/** 能源口方块：介质 + 电压等级 + 缓冲容量（约 1 秒的额定功率）+ 方向（设施取用 CONSUME / 设施产出 PRODUCE）。 */
public class EnergyPortBlock extends PortBlock {
    private final EnergyMedium medium;
    private final @Nullable VoltageTier tier;
    private final long capacity;

    public EnergyPortBlock(Properties properties, PortType type, PortRole role, EnergyMedium medium, @Nullable VoltageTier tier, long capacity) {
        super(properties, type, role, EnergyPortBlockEntity::new);
        this.medium = medium;
        this.tier = tier;
        this.capacity = capacity;
    }

    public EnergyMedium medium() {
        return medium;
    }

    public @Nullable VoltageTier tier() {
        return tier;
    }

    public long capacity() {
        return capacity;
    }
}
