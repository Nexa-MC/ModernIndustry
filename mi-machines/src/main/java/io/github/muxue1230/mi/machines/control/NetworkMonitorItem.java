package io.github.muxue1230.mi.machines.control;

import io.github.muxue1230.mi.api.control.DataLabeled;
import io.github.muxue1230.mi.api.machine.DataPointSink;
import io.github.muxue1230.mi.machines.control.plc.PlcBlock;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 手持网络监视器：右键数据线缆或网络上的任一设备，列出整个数据网络上的设备与主读数（不在网络上时报所在区块的污染）；
 * 潜行右键设施控制器，列出它公开的全部数据点。只读，不写任何设备。
 */
public class NetworkMonitorItem extends Item {
    /** 一次最多列出的行数（聊天栏放不下更多）。 */
    public static final int MAX_LINES = 20;

    public NetworkMonitorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level) || ctx.getPlayer() == null) return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
        Player player = ctx.getPlayer();
        BlockPos pos = ctx.getClickedPos();
        if (player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof ControllerBlockEntity c) {
            List<String> points = dataPoints(c);
            player.displayClientMessage(Component.translatable("mi.monitor.points", c.label(), points.size()).withStyle(ChatFormatting.GOLD), false);
            for (int i = 0; i < Math.min(MAX_LINES, points.size()); i++) player.displayClientMessage(Component.literal("  " + points.get(i)), false);
            if (points.size() > MAX_LINES) player.displayClientMessage(Component.translatable("mi.monitor.more", points.size() - MAX_LINES), false);
            return InteractionResult.CONSUME;
        }
        List<DataLabeled> devices = new ArrayList<>();
        if (level.getBlockEntity(pos) instanceof DataLabeled self) devices.add(self);
        for (DataLabeled d : DataNetwork.collect(level, pos)) if (!devices.contains(d)) devices.add(d);
        if (devices.isEmpty()) {
            // 不在数据网络上：报所在区块的污染读数（主规格 8.9），没有污染时提示没有设备
            var pollution = io.github.muxue1230.mi.machines.env.Pollution.get(level);
            if ((long) pollution.read(pos, 0) + pollution.read(pos, 1) + pollution.read(pos, 2) > 0) {
                player.displayClientMessage(io.github.muxue1230.mi.machines.env.EnvironmentMonitorBlock.report(level, pos), false);
            } else {
                player.displayClientMessage(Component.translatable("mi.monitor.none"), true);
            }
            return InteractionResult.CONSUME;
        }
        player.displayClientMessage(Component.translatable("mi.monitor.header", devices.size()).withStyle(ChatFormatting.GOLD), false);
        for (int i = 0; i < Math.min(MAX_LINES, devices.size()); i++) {
            DataLabeled d = devices.get(i);
            String name = d.label().isEmpty() ? "?" : d.label();
            player.displayClientMessage(Component.literal("  " + name + " = " + format(PlcBlock.PlcBlockEntity.readDevice(d, null))), false);
        }
        if (devices.size() > MAX_LINES) player.displayClientMessage(Component.translatable("mi.monitor.more", devices.size() - MAX_LINES), false);
        player.getCooldowns().addCooldown(this, 10);
        return InteractionResult.CONSUME;
    }

    /** 设施公开的数据点，「名字 = 值」，按设施写出的顺序。 */
    public static List<String> dataPoints(ControllerBlockEntity c) {
        List<String> out = new ArrayList<>();
        DataPointSink sink = new DataPointSink() {
            @Override public void put(String name, long value) { out.add(name + " = " + value); }
            @Override public void put(String name, double value) { out.add(name + " = " + format(value)); }
            @Override public void put(String name, boolean value) { out.add(name + " = " + (value ? 1 : 0)); }
            @Override public void put(String name, String value) { out.add(name + " = " + value); }
        };
        if (c.logic() != null) c.logic().writeDataPoints(sink);
        c.machine().writeDataPoints(sink);
        return out;
    }

    static String format(double v) {
        if (Double.isNaN(v)) return "—";
        if (v == Math.rint(v) && Math.abs(v) < 1e15) return Long.toString((long) v);
        return String.format(Locale.ROOT, "%.2f", v);
    }
}
