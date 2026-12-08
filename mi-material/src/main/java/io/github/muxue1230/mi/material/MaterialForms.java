package io.github.muxue1230.mi.material;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.material.FormKind;
import io.github.muxue1230.mi.api.material.MaterialForm;
import io.github.muxue1230.mi.api.unit.Units;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 形态注册表（主规格 2.1）。Core 内置十种形态；衍生模组在 MI 加载材料之前调用 {@link #register} 新增形态
 * （例如 MI: Nuclear 的燃料芯块）。
 */
public final class MaterialForms {
    private static final Map<ResourceLocation, MaterialForm> FORMS = new LinkedHashMap<>();
    private static boolean frozen;

    public static final MaterialForm DUST = builtin("dust", FormKind.ITEM, Units.INGOT_MB, "_dust");
    public static final MaterialForm GRANULE = builtin("granule", FormKind.ITEM, Units.INGOT_MB / 9, "_granule");
    public static final MaterialForm INGOT = builtin("ingot", FormKind.ITEM, Units.INGOT_MB, "_ingot");
    public static final MaterialForm PLATE = builtin("plate", FormKind.ITEM, Units.INGOT_MB, "_plate");
    public static final MaterialForm ROD = builtin("rod", FormKind.ITEM, Units.INGOT_MB / 2, "_rod");
    public static final MaterialForm WIRE = builtin("wire", FormKind.ITEM, Units.INGOT_MB / 4, "_wire");
    public static final MaterialForm PIPE = builtin("pipe", FormKind.ITEM, Units.INGOT_MB, "_pipe");
    public static final MaterialForm GEAR = builtin("gear", FormKind.ITEM, Units.INGOT_MB / 2, "_gear");
    public static final MaterialForm SCRAP = builtin("scrap", FormKind.ITEM, Units.INGOT_MB, "_scrap");
    /** 熔融态：流体形态，由平台层生成对应流体（尚未实现，见 README 的后续工作）。 */
    public static final MaterialForm MOLTEN = builtin("molten", FormKind.FLUID, Units.INGOT_MB, "_molten");

    private MaterialForms() {}

    private static MaterialForm builtin(String path, FormKind kind, long unit, String suffix) {
        return register(new MaterialForm(MiConstants.id(path), kind, unit, suffix));
    }

    public static synchronized MaterialForm register(MaterialForm form) {
        if (frozen) throw new IllegalStateException("材料形态已冻结，必须在 MI 加载材料之前注册：" + form.id());
        if (FORMS.putIfAbsent(form.id(), form) != null) {
            throw new IllegalArgumentException("重复的材料形态：" + form.id());
        }
        return form;
    }

    public static Optional<MaterialForm> get(ResourceLocation id) {
        return Optional.ofNullable(FORMS.get(id));
    }

    public static Collection<MaterialForm> all() {
        return Collections.unmodifiableCollection(FORMS.values());
    }

    static synchronized void freeze() {
        frozen = true;
    }
}
