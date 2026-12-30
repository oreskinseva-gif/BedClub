package com.bedclub.module;

import com.bedclub.module.modules.combat.AutoClickerLeft;
import com.bedclub.module.modules.combat.AutoClickerRight;
import com.bedclub.module.modules.visual.BedESP;
import com.bedclub.module.modules.visual.ESP;
import com.bedclub.module.modules.visual.Interface;
import com.bedclub.module.modules.visual.TNTTimer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Registers the BedClub modules.
 */
public final class ModuleManager {
    private static final List<Module> MODULES = new ArrayList<Module>();
    private static boolean initialized;

    private ModuleManager() {
    }

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        register(new AutoClickerLeft());
        register(new AutoClickerRight());
        register(new ESP());
        register(new BedESP());
        register(new TNTTimer());
        register(new Interface());
    }

    public static void register(Module module) {
        if (module != null) {
            MODULES.add(module);
        }
    }

    public static List<Module> getModules() {
        return Collections.unmodifiableList(MODULES);
    }

    public static List<Module> getModulesByCategory(Category category) {
        List<Module> result = new ArrayList<Module>();
        for (Module module : MODULES) {
            if (module.getCategory() == category) {
                result.add(module);
            }
        }
        return result;
    }

    public static Module getModule(String name) {
        if (name == null) {
            return null;
        }
        for (Module module : MODULES) {
            if (module.getName().equalsIgnoreCase(name)) {
                return module;
            }
        }
        return null;
    }
}
