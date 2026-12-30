package com.bedclub.module.modules.combat;

import com.bedclub.module.setting.BoolSetting;
import com.bedclub.module.setting.NumberSetting;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;

/**
 * Left-click AutoClicker ported from CrossSine (Normal, Jitter, Butterfly, Dynamic).
 */
public class AutoClickerLeft extends AutoClickerBase {
    private final BoolSetting swordOnly = add(new BoolSetting("Sword Only", false));
    private final NumberSetting jitterRotate = add(new NumberSetting("Jitter Rotate", 0.0D, 0.0D, 10.0D, 0.5D, "", 1));

    public AutoClickerLeft() {
        super("AutoClicker Left",
                "Left-click AutoClicker (CrossSine modes: Normal, Jitter, Butterfly, Dynamic).");
    }

    @Override
    protected boolean isButtonDown() {
        return mc.gameSettings.keyBindAttack.isKeyDown();
    }

    @Override
    protected boolean canClick() {
        if (!swordOnly.getValue()) {
            return true;
        }
        ItemStack held = mc.thePlayer.getHeldItem();
        if (held == null || !(held.getItem() instanceof ItemSword)) {
            return false;
        }
        return mc.objectMouseOver == null
                || mc.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK;
    }

    @Override
    protected void pressClick() {
        clickKey(mc.gameSettings.keyBindAttack);
        if (mode.is("Jitter") && jitterRotate.getValue() > 0.0D) {
            mc.thePlayer.rotationYaw += jitterRotation(jitterRotate.getValue());
            mc.thePlayer.rotationPitch += jitterRotation(jitterRotate.getValue());
        }
    }
}
