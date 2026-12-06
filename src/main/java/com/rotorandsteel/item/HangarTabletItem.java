package com.rotorandsteel.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Tactical Hangar & Pack Browser Tablet.
 * Right-click to open the interactive Rotor & Steel Hangar UI (browse built-in and custom
 * datapack/resourcepack vehicles, inspect 3D models/skins/weapons, switch HUD themes, and deploy blueprints).
 */
public class HangarTabletItem extends Item {
    private static Runnable clientScreenOpener = () -> {};

    public HangarTabletItem(Properties properties) {
        super(properties);
    }

    public static void setClientScreenOpener(Runnable opener) {
        clientScreenOpener = opener != null ? opener : () -> {};
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            clientScreenOpener.run();
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Right-click to open Tactical Hangar & Pack Browser")
                .withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.literal("Inspect vehicles, custom packs, weapons, and HUD themes")
                .withStyle(ChatFormatting.GRAY));
    }
}
