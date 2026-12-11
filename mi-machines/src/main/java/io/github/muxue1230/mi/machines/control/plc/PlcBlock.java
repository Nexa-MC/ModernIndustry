package io.github.muxue1230.mi.machines.control.plc;

import io.github.muxue1230.mi.api.MiApi;
import io.github.muxue1230.mi.api.control.DataLabeled;
import io.github.muxue1230.mi.api.machine.DataPointSink;
import io.github.muxue1230.mi.api.machine.MachineStatus;
import io.github.muxue1230.mi.api.plc.PlcCommand;
import io.github.muxue1230.mi.api.plc.PlcContext;
import io.github.muxue1230.mi.core.config.MiServerConfig;
import io.github.muxue1230.mi.core.gui.GuiDevice;
import io.github.muxue1230.mi.core.gui.GuiWriter;
import io.github.muxue1230.mi.logistics.pipe.ValveBlock;
import io.github.muxue1230.mi.machines.MiControl;
import io.github.muxue1230.mi.machines.control.BasicControllerBlock;
import io.github.muxue1230.mi.machines.control.ControlReadable;
import io.github.muxue1230.mi.machines.control.DataNetwork;
import io.github.muxue1230.mi.machines.control.RecipeSelectable;
import io.github.muxue1230.mi.machines.control.SensorBlock;
import io.github.muxue1230.mi.machines.control.ValveControlled;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 可编程控制器（主规格 5.4）：梯形图 + 功能块图 + 顺序功能图，见 {@link PlcProgram}。
 * 每台每扫描最多 {@link PlcProgram#MAX_INSTRUCTIONS} 条指令，扫描周期 1–20 tick（程序里 SCAN n，默认 4）。
 * 界面里直接写程序（也可以用书与笔右键写入）；运行 / 停止、清变量用界面按钮。变量随方块存盘。
 */
public class PlcBlock extends Block implements EntityBlock {
    public PlcBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlcBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return (l, pos, s, be) -> {
            if (l instanceof ServerLevel sl && be instanceof PlcBlockEntity p) p.tick(sl);
        };
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(state.getBlock())) DataNetwork.changed();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!newState.is(state.getBlock())) DataNetwork.changed();
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof PlcBlockEntity p ? p.signal : 0;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        String text = BasicControllerBlock.bookText(stack);
        if (text == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof PlcBlockEntity p) {
            p.setProgram(text);
            player.displayClientMessage(Component.translatable("mi.plc.loaded", p.program.networks().size(), p.program.errors().size()), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && io.github.muxue1230.mi.core.gui.GuiDevices.tryOpen(level, pos, player)) return InteractionResult.CONSUME;
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static class PlcBlockEntity extends BlockEntity implements GuiDevice, DataLabeled {
        private String source = "";
        private PlcProgram program = PlcProgram.EMPTY;
        private final PlcVm vm = new PlcVm();
        private boolean running = true;
        private int signal;
        private String label = "";
        private long lastScan = Long.MIN_VALUE / 2;
        private long cachedVersion = -1;
        private long cachedAt;
        private List<DataLabeled> devices = List.of();
        private List<String> missing = List.of();
        private long scans;

        public PlcBlockEntity(BlockPos pos, BlockState state) {
            super(MiControl.PLC_BLOCK_ENTITY.get(), pos, state);
        }

        public void setProgram(String text) {
            source = text;
            program = PlcProgram.parse(text);
            vm.load(program);
            setChanged();
        }

        public PlcProgram program() {
            return program;
        }

        public PlcVm vm() {
            return vm;
        }

        public boolean running() {
            return running;
        }

        public void setRunning(boolean on) {
            running = on;
            setChanged();
        }

        public int signal() {
            return signal;
        }

        /** 不能运行的原因（语言键）；能运行返回 null。 */
        public @Nullable String fault() {
            if (!program.errors().isEmpty()) return "mi.plc.fault.errors";
            if (program.cost() > PlcProgram.MAX_INSTRUCTIONS) return "mi.plc.fault.budget";
            return null;
        }

        @Override
        public String label() {
            return label;
        }

        @Override
        public void setLabel(String label) {
            this.label = label;
            setChanged();
            DataNetwork.changed();
        }

        void tick(ServerLevel level) {
            long now = level.getGameTime();
            int period = program.scanTicks();
            if (now - lastScan < period) return;
            // 刚放下 / 刚加载时没有上次扫描：按一个扫描周期计时（不能让定时器一下子走完）
            double dt = (lastScan < 0 ? period : Math.min(now - lastScan, 200)) / 20.0;
            lastScan = now;
            if (!running || program.isEmpty() || fault() != null) return;
            if (cachedVersion != DataNetwork.version() || now - cachedAt > 100) {
                devices = DataNetwork.collect(level, worldPosition);
                cachedVersion = DataNetwork.version();
                cachedAt = now;
            }
            vm.scan(new WorldIo(level, now), dt);
            missing = List.copyOf(vm.missing());
            scans++;
            if (scans % 20 == 0) setChanged();
        }

        private @Nullable DataLabeled find(String name) {
            for (DataLabeled d : devices) if (d.label().equals(name)) return d;
            return null;
        }

        /** 设施的数据点（按名字，不分大小写）；没有返回 NaN。 */
        static double dataPoint(ControllerBlockEntity c, String field) {
            double[] found = {Double.NaN};
            DataPointSink sink = new DataPointSink() {
                @Override public void put(String name, long value) { if (name.equalsIgnoreCase(field)) found[0] = value; }
                @Override public void put(String name, double value) { if (name.equalsIgnoreCase(field)) found[0] = value; }
                @Override public void put(String name, boolean value) { if (name.equalsIgnoreCase(field)) found[0] = value ? 1 : 0; }
                @Override public void put(String name, String value) {}
            };
            if (c.logic() != null) c.logic().writeDataPoints(sink);
            c.machine().writeDataPoints(sink);
            return found[0];
        }

        private final class WorldIo implements PlcVm.Io {
            final ServerLevel level;
            final long now;
            int budget = MiServerConfig.plcBudgetPerScan;

            WorldIo(ServerLevel level, long now) {
                this.level = level;
                this.now = now;
            }

            @Override
            public double read(String device, @Nullable String field) {
                if (device.equalsIgnoreCase("redstone") && field == null) return level.getBestNeighborSignal(worldPosition);
                DataLabeled d = find(device);
                if (d == null) return Double.NaN;
                String f = field == null ? "" : field.toUpperCase(Locale.ROOT);
                if (d instanceof SensorBlock.SensorBlockEntity s) return s.read();
                if (d instanceof ValveBlock.ValveBlockEntity v) return v.opening();
                if (d instanceof PlcBlockEntity other) {
                    if (f.isEmpty()) return other.signal;
                    for (Map.Entry<String, Double> e : other.vm.memory().entrySet()) {
                        if (e.getKey().equalsIgnoreCase(field)) return e.getValue();
                    }
                    return Double.NaN;
                }
                if (d instanceof ControllerBlockEntity c) {
                    boolean on = c.machine().status() == MachineStatus.RUNNING;
                    return switch (f) {
                        case "" -> c.logic() instanceof ControlReadable cr && !Double.isNaN(cr.controlValue()) ? cr.controlValue() : on ? 1 : 0;
                        case "RUNNING", "RUN" -> on ? 1 : 0;
                        case "ON" -> c.machine().status() != MachineStatus.OFF ? 1 : 0;
                        case "FORMED" -> c.state() == io.github.muxue1230.mi.api.multiblock.StructureState.FORMED ? 1 : 0;
                        case "RECIPE" -> c.logic() instanceof RecipeSelectable rs ? rs.selectedRecipe() : 0;
                        default -> dataPoint(c, field);
                    };
                }
                return Double.NaN;
            }

            @Override
            public boolean write(String device, String field, double value) {
                if (device.isEmpty() && field.equals("SIGNAL")) {
                    setSignal(level, (int) Math.max(0, Math.min(15, Math.round(value))));
                    return true;
                }
                DataLabeled d = find(device);
                if (d == null) return false;
                switch (field.toUpperCase(Locale.ROOT)) {
                    case "RUN" -> {
                        if (!(d instanceof ControllerBlockEntity c)) return false;
                        if (PlcVm.truth(value)) {
                            if (c.machine().status() == MachineStatus.OFF) c.machine().turnOn(now);
                        } else if (c.machine().status() != MachineStatus.OFF) {
                            c.machine().turnOff(BasicControllerBlock.STOPPED_BY_PLC, now);
                        }
                    }
                    case "OPEN" -> {
                        int pct = value < 0 ? -1 : (int) Math.round(Math.min(100, value));
                        if (d instanceof ValveBlock.ValveBlockEntity v) {
                            if (v.opening() != Math.max(0, pct)) v.setOpening(Math.max(0, pct));
                        } else if (d instanceof ControllerBlockEntity c && c.logic() instanceof ValveControlled vc) {
                            vc.setValveOpening(pct);
                        } else {
                            return false;
                        }
                    }
                    case "RECIPE" -> {
                        if (!(d instanceof ControllerBlockEntity c) || !(c.logic() instanceof RecipeSelectable rs)) return false;
                        int n = (int) Math.max(0, Math.round(value));
                        if (rs.selectedRecipe() != n) {
                            rs.selectRecipe(n);
                            c.setChanged();
                        }
                    }
                    default -> {
                        return false;
                    }
                }
                return true;
            }

            @Override
            public PlcVm.CallStatus call(String command, Map<String, Object> args, Map<String, Object> state, Map<String, Double> out) {
                ResourceLocation id = ResourceLocation.tryParse(command);
                PlcCommand cmd = id == null ? null : MiApi.plc().command(id).orElse(null);
                if (cmd == null) {
                    out.put("ERR", 1.0);
                    return PlcVm.CallStatus.FAILED;
                }
                CompoundTag a = new CompoundTag();
                args.forEach((k, v) -> {
                    if (v instanceof String s) a.putString(k, s);
                    else a.putDouble(k, (Double) v);
                });
                CompoundTag st = (CompoundTag) state.computeIfAbsent("$tag", k -> new CompoundTag());
                CompoundTag result = new CompoundTag();
                PlcContext ctx = new PlcContext() {
                    @Override public ServerLevel level() { return level; }
                    @Override public BlockPos plcPos() { return worldPosition; }
                    @Override public long gameTime() { return now; }
                    @Override public int budget() { return budget; }
                    @Override public boolean spend(int units) {
                        if (units > budget) return false;
                        budget -= units;
                        return true;
                    }
                    @Override public CompoundTag state() { return st; }
                };
                PlcCommand.Status s = cmd.execute(ctx, a, result);
                for (String k : result.getAllKeys()) {
                    if (result.get(k) instanceof NumericTag n) out.put(k.toUpperCase(Locale.ROOT), n.getAsDouble());
                }
                return switch (s) {
                    case DONE -> PlcVm.CallStatus.DONE;
                    case PENDING -> PlcVm.CallStatus.PENDING;
                    case FAILED -> PlcVm.CallStatus.FAILED;
                };
            }
        }

        private void setSignal(ServerLevel level, int value) {
            if (signal == value) return;
            signal = value;
            setChanged();
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }

        // ---------------- 界面 ----------------

        @Override
        public void writeGui(GuiWriter out) {
            out.editor(0, source, true, Component.translatable("mi.plc.hint"));
            String fault = fault();
            Component state = fault != null ? Component.translatable("mi.plc.state.fault").withStyle(ChatFormatting.RED)
                    : running ? Component.translatable("mi.plc.state.run").withStyle(ChatFormatting.DARK_GREEN)
                    : Component.translatable("mi.plc.state.stop").withStyle(ChatFormatting.GOLD);
            out.value(Component.translatable("mi.gui.state"), state);
            out.value(Component.translatable("mi.gui.cost"), program.cost() + " / " + PlcProgram.MAX_INSTRUCTIONS);
            out.value(Component.translatable("mi.plc.scan"), program.scanTicks() + " tick");
            out.value(Component.translatable("mi.gui.signal"), Integer.toString(signal));
            out.button(1, Component.translatable(running ? "mi.plc.stop" : "mi.plc.run"));
            out.button(2, Component.translatable("mi.plc.reset"));
            if (fault != null) out.line(Component.translatable(fault).withStyle(ChatFormatting.RED));
            int n = 0;
            for (PlcProgram.Error e : program.errors()) {
                if (n++ >= 4) break;
                out.line(Component.translatable("mi.basic_controller.error", e.line(), e.message()).withStyle(ChatFormatting.RED));
            }
            if (!missing.isEmpty()) out.line(Component.translatable("mi.basic_controller.missing", String.join(", ", missing)).withStyle(ChatFormatting.GOLD));
            int shown = 0;
            for (Map.Entry<String, Double> e : vm.memory().entrySet()) {
                if (e.getKey().contains("$") || shown >= 8) continue;
                shown++;
                double v = e.getValue();
                out.value(Component.literal(e.getKey()), v == Math.rint(v) && Math.abs(v) < 1e12 ? Long.toString((long) v)
                        : String.format(Locale.ROOT, "%.2f", v));
            }
            out.diagram(PlcDiagram.build(program, vm.memory()));
        }

        @Override
        public boolean guiText(ServerPlayer player, int id, String text) {
            if (id != 0) return false;
            setProgram(text);
            return true;
        }

        @Override
        public boolean guiButton(ServerPlayer player, int id) {
            switch (id) {
                case 1 -> setRunning(!running);
                case 2 -> vm.reset();
                default -> {
                    return false;
                }
            }
            return true;
        }

        // ---------------- 存盘 ----------------

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.putString("program", source);
            tag.putBoolean("running", running);
            tag.putInt("signal", signal);
            if (!label.isEmpty()) tag.putString("label", label);
            CompoundTag mem = new CompoundTag();
            vm.memory().forEach(mem::putDouble);
            tag.put("memory", mem);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            source = tag.getString("program");
            running = !tag.contains("running") || tag.getBoolean("running");
            signal = tag.getInt("signal");
            label = tag.getString("label");
            vm.memory().clear();
            CompoundTag mem = tag.getCompound("memory");
            for (String k : mem.getAllKeys()) {
                if (mem.get(k) instanceof NumericTag n) vm.memory().put(k, n.getAsDouble());
            }
            program = PlcProgram.parse(source);
            vm.load(program);
        }
    }
}
