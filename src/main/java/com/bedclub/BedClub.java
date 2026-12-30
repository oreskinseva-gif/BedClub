package com.bedclub;

import com.bedclub.gui.ClickGui;
import com.bedclub.module.Module;
import com.bedclub.module.ModuleManager;
import com.bedclub.util.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

@Mod(
        modid = BedClub.MODID,
        name = BedClub.NAME,
        version = BedClub.VERSION,
        clientSideOnly = true,
        acceptedMinecraftVersions = "[1.8.9]"
)
public class BedClub {
    public static final String MODID = "bedclub";
    public static final String NAME = "BedClub";
    public static final String VERSION = "1.0.0";

    /** Key that opens and closes the ClickGUI. Change it here if you want another key. */
    public static final int OPEN_GUI_KEY = Keyboard.KEY_RSHIFT;

    private boolean guiKeyHeld;
    private boolean initialized;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (initialized) {
            return;
        }
        initialized = true;

        ModuleManager.init();
        ConfigManager.load();

        MinecraftForge.EVENT_BUS.register(this);

        for (Module module : ModuleManager.getModules()) {
            MinecraftForge.EVENT_BUS.register(module);
        }

        // CrossSine-style autosave safety net: don't lose the last change when the game closes.
        Runtime.getRuntime().addShutdownHook(new Thread("BedClub-Autosave") {
            @Override
            public void run() {
                try {
                    ConfigManager.flush();
                } catch (Throwable ignored) {
                }
            }
        });

        System.out.println("[" + NAME + "] Loaded " + ModuleManager.getModules().size()
                + " modules. ClickGUI key: " + Keyboard.getKeyName(OPEN_GUI_KEY));
    }

    /**
     * Polled once per client tick instead of using InputEvent.KeyInputEvent:
     * in 1.8.9 Forge fires that event once per tick with the last keyboard event only,
     * so a quick RSHIFT press/release could be missed while another key changed too.
     */
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        // Autosave pending config changes (CrossSine-style smart save).
        ConfigManager.autoSaveTick();

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) {
            guiKeyHeld = false;
            return;
        }

        boolean down = Keyboard.isKeyDown(OPEN_GUI_KEY);
        if (down && !guiKeyHeld) {
            if (mc.currentScreen instanceof ClickGui) {
                // While typing in the search bar or config name, Shift is a modifier key.
                if (!((ClickGui) mc.currentScreen).isTyping()) {
                    mc.displayGuiScreen(null);
                }
            } else if (mc.currentScreen == null) {
                mc.displayGuiScreen(new ClickGui());
            }
        }
        guiKeyHeld = down;
    }
}
