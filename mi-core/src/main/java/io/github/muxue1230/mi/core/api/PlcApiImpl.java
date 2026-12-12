package io.github.muxue1230.mi.core.api;

import io.github.muxue1230.mi.api.plc.PlcApi;
import io.github.muxue1230.mi.api.plc.PlcCommand;
import io.github.muxue1230.mi.core.config.MiServerConfig;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** {@link PlcApi} 的 Core 实现：指令注册表；预算参数读服务端配置。PLC 本体见 mi-machines 的 control.plc。 */
public final class PlcApiImpl implements PlcApi {
    public static final PlcApiImpl INSTANCE = new PlcApiImpl();
    private final Map<ResourceLocation, PlcCommand> commands = new ConcurrentHashMap<>();

    private PlcApiImpl() {}

    @Override
    public void registerCommand(PlcCommand command) {
        if (commands.putIfAbsent(command.id(), command) != null) {
            throw new IllegalStateException("PLC 指令重复注册：" + command.id());
        }
    }

    @Override
    public Optional<PlcCommand> command(ResourceLocation id) {
        return Optional.ofNullable(commands.get(id));
    }

    @Override
    public Collection<PlcCommand> commands() {
        return List.copyOf(commands.values());
    }

    @Override
    public int scanPeriodTicks() {
        return MiServerConfig.plcScanPeriodTicks;
    }

    @Override
    public int budgetPerScan() {
        return MiServerConfig.plcBudgetPerScan;
    }
}
