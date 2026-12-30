package com.bedclub.module.modules.combat;

import com.bedclub.module.Category;
import com.bedclub.module.Module;
import com.bedclub.module.setting.ModeSetting;
import com.bedclub.module.setting.NumberSetting;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Random;

/**
 * Shared AutoClicker logic ported from CrossSine's AutoClicker.kt
 * (Normal / Jitter / Butterfly / Dynamic delay profiles, up to 40 CPS).
 * Left and right buttons are separate modules: AutoClickerLeft / AutoClickerRight.
 */
public abstract class AutoClickerBase extends Module {
    private static final long NANOS_PER_MILLI = 1_000_000L;
    private static final long MIN_CLICK_DELAY = 20L * NANOS_PER_MILLI; // 50 CPS ceiling
    private static final int MAX_BURST = 8;

    protected final ModeSetting mode = add(new ModeSetting("Mode", "Normal",
            "Normal", "Jitter", "Butterfly", "Dynamic"));
    protected final NumberSetting minCps = add(new NumberSetting("Min CPS", 7.0D, 1.0D, 40.0D, 1.0D));
    protected final NumberSetting maxCps = add(new NumberSetting("Max CPS", 12.0D, 1.0D, 40.0D, 1.0D));
    protected final NumberSetting dynamicStep = add(new NumberSetting("Dynamic Step", 1.0D, 1.0D, 5.0D, 1.0D));

    private final Random random = new Random();

    private boolean wasDown;
    private long nextClickNs;
    private double dynamicCps = -1.0D;
    private boolean increasing = true;
    private long lastDynamicUpdateMs;

    protected AutoClickerBase(String name, String description) {
        super(name, description, Category.COMBAT);
    }

    protected abstract boolean isButtonDown();

    protected abstract void pressClick();

    protected boolean canClick() {
        return true;
    }

    protected void onButtonReleased() {
    }

    @Override
    protected void onEnable() {
        resetState();
    }

    @Override
    protected void onDisable() {
        resetState();
    }

    private void resetState() {
        wasDown = false;
        nextClickNs = 0L;
        dynamicCps = -1.0D;
        increasing = true;
        lastDynamicUpdateMs = 0L;
        onButtonReleased();
    }

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        if (!isEnabled() || mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        if (mc.currentScreen != null || !mc.inGameHasFocus || !canClick()) {
            resetState();
            return;
        }

        long now = System.nanoTime();
        if (!isButtonDown()) {
            wasDown = false;
            nextClickNs = 0L;
            onButtonReleased();
            return;
        }

        if (!wasDown) {
            wasDown = true;
            // Small reaction delay after pressing the button, like a real hand.
            nextClickNs = now + (20L + random.nextInt(46)) * NANOS_PER_MILLI;
            return;
        }

        int burst = 0;
        while (now >= nextClickNs && burst < MAX_BURST) {
            pressClick();
            nextClickNs += nextClickDelayNs(now);
            burst++;
        }
        // If the game froze for a long time, don't queue a huge catch-up burst afterwards.
        if (burst > 0 && now - nextClickNs > 250L * NANOS_PER_MILLI) {
            nextClickNs = now;
        }
    }

    protected void clickKey(KeyBinding binding) {
        int keyCode = binding.getKeyCode();
        if (keyCode != 0) {
            // Adds a queued press; Minecraft processes queued presses on the next tick.
            KeyBinding.onTick(keyCode);
        }
    }

    private long nextClickDelayNs(long nowNs) {
        String currentMode = mode.getValue();
        long delayMs;
        if ("Jitter".equalsIgnoreCase(currentMode)) {
            delayMs = jitterDelay();
        } else if ("Butterfly".equalsIgnoreCase(currentMode)) {
            delayMs = butterflyDelay();
        } else if ("Dynamic".equalsIgnoreCase(currentMode)) {
            delayMs = dynamicDelay(nowNs);
        } else {
            // CrossSine Normal: TimeUtils.randomClickDelay(minCPS, maxCPS)
            int min = Math.max(1, Math.min(40, (int) Math.round(Math.min(minCps.getValue(), maxCps.getValue()))));
            int max = Math.max(1, Math.min(40, (int) Math.round(Math.max(minCps.getValue(), maxCps.getValue()))));
            double low = 1000.0D / max;
            double high = 1000.0D / min;
            delayMs = Math.round(low + random.nextDouble() * (high - low + 1.0D));
        }
        return Math.max(MIN_CLICK_DELAY, delayMs * NANOS_PER_MILLI);
    }

    private long jitterDelay() {
        if (random.nextInt(13) < 3) {
            if (random.nextInt(2) == 0) {
                return randomBetween(98, 102);
            }
            return randomBetween(114, 117);
        }
        if (random.nextInt(4) == 0) {
            return randomBetween(64, 69);
        }
        return randomBetween(83, 85);
    }

    private long butterflyDelay() {
        if (random.nextInt(10) == 0) {
            return randomBetween(225, 250);
        }
        if (random.nextInt(6) == 0) {
            return randomBetween(89, 94);
        }
        if (random.nextInt(3) == 0) {
            return randomBetween(95, 103);
        }
        if (random.nextInt(3) == 0) {
            return randomBetween(115, 123);
        }
        return random.nextBoolean() ? randomBetween(131, 136) : randomBetween(165, 174);
    }

    private long dynamicDelay(long nowNs) {
        long nowMs = nowNs / NANOS_PER_MILLI;
        if (dynamicCps < 0.0D) {
            dynamicCps = Math.min(minCps.getValue(), maxCps.getValue());
            lastDynamicUpdateMs = nowMs;
        }
        if (nowMs - lastDynamicUpdateMs >= 200L + random.nextInt(300)) {
            lastDynamicUpdateMs = nowMs;
            increasing = !increasing;
        }
        double min = Math.min(minCps.getValue(), maxCps.getValue());
        double max = Math.max(minCps.getValue(), maxCps.getValue());
        int maxStep = Math.max(1, (int) Math.round(dynamicStep.getValue()));
        int step = 1 + random.nextInt(maxStep);
        dynamicCps = increasing ? Math.min(max, dynamicCps + step) : Math.max(min, dynamicCps - step);
        return Math.max(1L, Math.round(1000.0D / dynamicCps));
    }

    private long randomBetween(int minInclusive, int maxExclusive) {
        int span = Math.max(1, maxExclusive - minInclusive);
        return minInclusive + random.nextInt(span);
    }

    protected float jitterRotation(double amount) {
        if (amount <= 0.0D) {
            return 0.0F;
        }
        return (float) ((random.nextDouble() * 2.0D - 1.0D) * amount);
    }
}
