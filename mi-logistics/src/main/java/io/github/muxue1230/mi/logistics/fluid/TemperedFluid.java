package io.github.muxue1230.mi.logistics.fluid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.muxue1230.mi.api.unit.Temperature;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * 与加载器无关的「带温度流体量」（主规格 5.2）。平台层把它与加载器的流体栈 + {@code mi:temperature} 组件互相转换。
 *
 * @param amount      mB
 * @param temperature 0.1 K
 */
public record TemperedFluid(Fluid fluid, long amount, int temperature) {
    public static final TemperedFluid EMPTY = new TemperedFluid(Fluids.EMPTY, 0, Temperature.AMBIENT);

    public static final Codec<TemperedFluid> CODEC = RecordCodecBuilder.create(i -> i.group(
            BuiltInRegistries.FLUID.byNameCodec().fieldOf("fluid").forGetter(TemperedFluid::fluid),
            Codec.LONG.fieldOf("amount").forGetter(TemperedFluid::amount),
            Codec.INT.optionalFieldOf("temperature", Temperature.AMBIENT).forGetter(TemperedFluid::temperature)
    ).apply(i, TemperedFluid::new));

    public boolean isEmpty() {
        return fluid == Fluids.EMPTY || amount <= 0;
    }

    public TemperedFluid withAmount(long amount) {
        return amount <= 0 ? EMPTY : new TemperedFluid(fluid, amount, temperature);
    }

    /** 同种流体汇合：按质量加权取平均温度（同种流体密度相同，即按体积加权）。 */
    public TemperedFluid mix(TemperedFluid other) {
        if (other.isEmpty()) return this;
        if (isEmpty()) return other;
        if (fluid != other.fluid) throw new IllegalArgumentException("只能混合同种流体");
        long total = amount + other.amount;
        return new TemperedFluid(fluid, total, FluidThermal.mixTemperature(amount, temperature, other.amount, other.temperature));
    }
}
