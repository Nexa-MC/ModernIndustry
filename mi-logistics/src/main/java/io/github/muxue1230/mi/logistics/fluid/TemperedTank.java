package io.github.muxue1230.mi.logistics.fluid;

import io.github.muxue1230.mi.api.fluid.TemperedFluid;
import io.github.muxue1230.mi.api.material.PurityGrade;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.api.unit.Units;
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
        return fill(new TemperedFluid(fluid, amount, temperature), simulate);
    }

    /** 注入一份流体，保留它的压力与纯度（与罐内同种流体混合）。@return 实际接收量 mB */
    public long fill(TemperedFluid f, boolean simulate) {
        if (f.amount() <= 0 || !accepts(f.fluid())) return 0;
        long n = Math.min(f.amount(), space());
        if (n <= 0) return 0;
        if (!simulate) {
            content = content.mix(f.withAmount(n));
            onChange.run();
        }
        return n;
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
            content = content.withTemperature(temperature);
            onChange.run();
        }
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (!content.isEmpty()) {
            tag.putString("fluid", BuiltInRegistries.FLUID.getKey(content.fluid()).toString());
            tag.putLong("amount", content.amount());
            tag.putInt("temperature", content.temperature());
            tag.putLong("pressure", content.pressure());
            tag.putString("purity", content.purity().getSerializedName());
        }
        return tag;
    }

    public void load(CompoundTag tag) {
        content = TemperedFluid.EMPTY;
        if (!tag.contains("fluid")) return;
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("fluid"));
        Fluid f = id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(id);
        if (f == Fluids.EMPTY) return;
        long pressure = tag.contains("pressure") ? tag.getLong("pressure") : Units.ATMOSPHERE_PA;
        PurityGrade purity = PurityGrade.CODEC.byName(tag.getString("purity"), TemperedFluid.DEFAULT_PURITY);
        content = new TemperedFluid(f, Math.min(capacity, tag.getLong("amount")), tag.getInt("temperature"), pressure, purity);
    }
}
