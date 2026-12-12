package io.github.muxue1230.mi.neoforge;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import io.github.muxue1230.mi.multiblock.world.StructureInstance;
import io.github.muxue1230.mi.multiblock.world.StructureWorlds;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * {@code /mi profile [数量]}：列出业务逻辑平均耗时最高的结构（多方块框架 9.2）；
 * {@code /mi profile reset} 清零统计。需要 2 级权限。
 */
public final class MiCommands {
    private MiCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("mi").requires(s -> s.hasPermission(2))
                .then(Commands.literal("profile")
                        .executes(c -> profile(c.getSource(), 10))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 100))
                                .executes(c -> profile(c.getSource(), IntegerArgumentType.getInteger(c, "count"))))
                        .then(Commands.literal("reset").executes(c -> reset(c.getSource())))));
    }

    record Row(ServerLevel level, StructureInstance inst, double avgMicros, double maxMicros, int ticks) {}

    static List<Row> rows(net.minecraft.server.MinecraftServer server) {
        List<Row> rows = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            for (StructureInstance inst : StructureWorlds.get(level).liveInstances()) {
                if (inst.profTicks() == 0) continue;
                rows.add(new Row(level, inst, inst.profNanos() / 1000.0 / inst.profTicks(), inst.profMaxNanos() / 1000.0, inst.profTicks()));
            }
        }
        rows.sort(Comparator.comparingDouble(Row::avgMicros).reversed());
        return rows;
    }

    private static int profile(CommandSourceStack src, int count) {
        List<Row> rows = rows(src.getServer());
        if (rows.isEmpty()) {
            src.sendSuccess(() -> Component.translatable("mi.command.profile.empty"), false);
            return 0;
        }
        double total = rows.stream().mapToDouble(r -> r.avgMicros()).sum();
        src.sendSuccess(() -> Component.translatable("mi.command.profile.header", rows.size(),
                String.format(java.util.Locale.ROOT, "%.1f", total)).withStyle(ChatFormatting.GOLD), false);
        for (int i = 0; i < Math.min(count, rows.size()); i++) {
            Row r = rows.get(i);
            var pos = r.inst().controller().getBlockPos();
            Component name = Component.translatable(ControllerBlockEntity.structureNameKey(r.inst().definition().id()));
            Component line = Component.translatable("mi.command.profile.row", i + 1, name,
                    pos.getX() + " " + pos.getY() + " " + pos.getZ(), r.level().dimension().location().toString(),
                    String.format(java.util.Locale.ROOT, "%.1f", r.avgMicros()),
                    String.format(java.util.Locale.ROOT, "%.1f", r.maxMicros()), r.ticks());
            src.sendSuccess(() -> line, false);
        }
        return rows.size();
    }

    private static int reset(CommandSourceStack src) {
        int n = 0;
        for (ServerLevel level : src.getServer().getAllLevels()) {
            for (StructureInstance inst : StructureWorlds.get(level).liveInstances()) {
                inst.resetProfile();
                n++;
            }
        }
        int fn = n;
        src.sendSuccess(() -> Component.translatable("mi.command.profile.reset", fn), false);
        return n;
    }
}
