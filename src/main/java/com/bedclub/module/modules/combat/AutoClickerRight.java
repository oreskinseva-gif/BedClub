package com.bedclub.module.modules.combat;

import com.bedclub.module.setting.BoolSetting;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

/**
 * Right-click AutoClicker (CrossSine delay modes) for using items and placing blocks.
 */
public class AutoClickerRight extends AutoClickerBase {
    private final BoolSetting blocksOnly = add(new BoolSetting("Blocks Only", false));

    public AutoClickerRight() {
        super("AutoClicker Right",
                "Right-click AutoClicker (CrossSine modes: Normal, Jitter, Butterfly, Dynamic).");
    }

    @Override
    protected boolean isButtonDown() {
        return mc.gameSettings.keyBindUseItem.isKeyDown();
    }

    @Override
    protected boolean canClick() {
        if (!blocksOnly.getValue()) {
            return true;
        }
        ItemStack held = mc.thePlayer.getHeldItem();
        return held != null && held.getItem() instanceof ItemBlock;
    }

    @Override
    protected void pressClick() {
        clickKey(mc.gameSettings.keyBindUseItem);
    }
}
