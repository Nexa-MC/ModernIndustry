package io.github.muxue1230.mi.material.item;

import io.github.muxue1230.mi.api.material.Material;
import io.github.muxue1230.mi.api.material.MaterialForm;
import io.github.muxue1230.mi.api.material.PurityGrade;
import io.github.muxue1230.mi.material.Purity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * 自动生成的材料物品（钢锭、铜线……）。名称由「材料名 + 形态名」自动拼接（主规格 8.7），
 * 新增材料只需翻译材料名。贴图按形态共用模板，由材料颜色着色。
 */
public class MaterialItem extends Item {
    private final Material material;
    private final MaterialForm form;

    public MaterialItem(Material material, MaterialForm form, Properties properties) {
        super(properties);
        this.material = material;
        this.form = form;
    }

    public Material material() {
        return material;
    }

    public MaterialForm form() {
        return form;
    }

    public int color() {
        return material.color();
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(form.translationKey(), Component.translatable(material.translationKey()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        PurityGrade grade = Purity.get(stack);
        tooltip.add(Component.translatable("mi.tooltip.purity", Component.translatable(grade.translationKey()))
                .withStyle(ChatFormatting.GRAY));
    }
}
