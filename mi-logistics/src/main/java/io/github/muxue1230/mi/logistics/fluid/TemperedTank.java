package io.github.muxue1230.mi.logistics.fluid;

import io.github.muxue1230.mi.api.unit.Temperature;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * 单种流体的储罐，记录温度。注入同种流体时按体积加权混合温度（主规格 5.2）。
 * 与加载器无关：平台层把它包装成加载器的流体能力。
 */
public class TemperedTank {
    private final long capacity;
    private TemperedFluid content = TemperedFluid.EMPTY;
    private Runnable onChange = () -> {};

    public TemperedTank(long capacity) {
        this.capacity = capacity;
    }

    public void setOnChange(Runnable onChange) {
        this.onChange = onChange;
    }

    public long capacity() {
        return capacity;
    }

    public TemperedFluid content() {
        return content;
    }

    public Fluid fluid() {
        return content.fluid();
    }

    public long amount() {
        return content.amount();
    }

    public int temperature() {
        return content.isEmpty() ? Temperature.AMBIENT : content.temperature();
    }

    public boolean isEmpty() {
        return content.isEmpty();
    }

    public long space() {
        return capacity - content.amount();
    }

    /** 能否接收这种流体（空罐或同种）。子类可加过滤。 */
    public boolean accepts(Fluid fluid) {
        return fluid != Fluids.EMPTY && (content.isEmpty() || content.fluid() == fluid);
    }

    /** @return 实际接收量 mB */
    public long fill(Fluid fluid, long amount, int temperature, boolean simulate) {
        if (amount <= 0 || !accepts(fluid)) return 0;
        long n = Math.min(amount, space());
        if (n <= 0) return 0;
        if (!simulate) {
            content = content.mix(new TemperedFluid(fluid, n, temperature));
            onChange.run();
        }
        return n;
    }

    public long fill(TemperedFluid f, boolean simulate) {
        return fill(f.fluid(), f.amount(), f.temperature(), simulate);
    }

    /** 取出至多 amount mB；fluid 为 null 时不限种类。 */
    public TemperedFluid drain(Fluid fluid, long amount, boolean simulate) {
        if (content.isEmpty() || amount <= 0) return TemperedFluid.EMPTY;
        if (fluid != null && content.fluid() != fluid) return TemperedFluid.EMPTY;
        long n = Math.min(amount, content.amount());
        TemperedFluid out = content.withAmount(n);
        if (!simulate) {
            content = content.withAmount(content.amount() - n);
            onChange.run();
        }
        return out;
    }

    /** 设定温度（设施内部加热 / 冷却用）。 */
    public void setTemperature(int temperature) {
        if (!content.isEmpty() && content.temperature() != temperature) {
            content = new TemperedFluid(content.fluid(), content.amount(), temperature);
            onChange.run();
        }
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (!content.isEmpty()) {
            tag.putString("fluid", BuiltInRegistries.FLUID.getKey(content.fluid()).toString());
            tag.putLong("amount", content.amount());
            tag.putInt("temperature", content.temperature());
        }
        return tag;
    }

    public void load(CompoundTag tag) {
        content = TemperedFluid.EMPTY;
        if (!tag.contains("fluid")) return;
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("fluid"));
        Fluid f = id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(id);
        if (f != Fluids.EMPTY) content = new TemperedFluid(f, Math.min(capacity, tag.getLong("amount")), tag.getInt("temperature"));
    }
}
