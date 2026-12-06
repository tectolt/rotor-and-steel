package com.rotorandsteel.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class WrenchItem extends Item {
    public WrenchItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Right-click vehicle: Repair +35 HP").withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.literal("Shift + Right-click empty vehicle: Pack into item").withStyle(ChatFormatting.YELLOW));
    }
}
