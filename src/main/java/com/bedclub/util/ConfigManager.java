package com.bedclub.util;

import com.bedclub.module.Module;
import com.bedclub.module.ModuleManager;
import com.bedclub.module.setting.BoolSetting;
import com.bedclub.module.setting.ModeSetting;
import com.bedclub.module.setting.NumberSetting;
import com.bedclub.module.setting.Setting;
import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * BedClub configuration system with smart autosave (CrossSine-style):
 * every module or setting change marks the config dirty, pending changes are
 * written by autoSaveTick() at most once every 5 seconds, and flushed on GUI
 * close / game shutdown.
 *
 * Global options live in config/bedclub.properties, every module configuration
 * in its own file under config/bedclub/config-N.properties.
 */
public final class ConfigManager {
    private static final Logger LOGGER = LogManager.getLogger("BedClub");
    private static final String FILE_NAME = "bedclub.properties";
    private static final String CONFIG_DIR_NAME = "bedclub";
    private static final String EXTENSION = ".properties";
    private static final String DEFAULT_CONFIG_NAME = "Default";
    private static final int MAX_CONFIG_NAME_LENGTH = 24;

    private static String activeConfigId = "";
    private static String activeConfigName = DEFAULT_CONFIG_NAME;
    private static boolean defaultsCaptured = false;

    private static boolean loading = false;
    private static volatile boolean dirty = false;
    private static long lastAutoSaveMs = System.currentTimeMillis();
    private static final long AUTO_SAVE_INTERVAL_MS = 5000L;

    private static final Map<Module, Boolean> DEFAULT_ENABLED = new HashMap<Module, Boolean>();
    private static final Map<Setting, Boolean> DEFAULT_BOOLS = new HashMap<Setting, Boolean>();
    private static final Map<Setting, Double> DEFAULT_NUMBERS = new HashMap<Setting, Double>();
    private static final Map<Setting, String> DEFAULT_MODES = new HashMap<Setting, String>();

    private static final List<ConfigEntry> CONFIG_CACHE = new ArrayList<ConfigEntry>();

    private static final Comparator<ConfigEntry> CONFIG_COMPARATOR = new Comparator<ConfigEntry>() {
        @Override
        public int compare(ConfigEntry first, ConfigEntry second) {
            int firstNumber = configNumber(first.getId());
            int secondNumber = configNumber(second.getId());
            if (firstNumber > 0 && secondNumber > 0) {
                if (firstNumber != secondNumber) {
                    return firstNumber < secondNumber ? -1 : 1;
                }
            } else if (firstNumber > 0) {
                return -1;
            } else if (secondNumber > 0) {
                return 1;
            }
            return first.getId().compareToIgnoreCase(second.getId());
        }
    };

    /** A saved configuration shown in the config panel. */
    public static final class ConfigEntry {
        private final String id;
        private final String name;

        ConfigEntry(String id, String name) {
            this.id = id;
            this.name = name;
        }

        public String getId() {
            return id;
        }

        public String getName() {
            return name;
        }
    }

    private ConfigManager() {
    }

    public static File getConfigFile() {
        File dir = new File(Minecraft.getMinecraft().mcDataDir, "config");
        return new File(dir, FILE_NAME);
    }

    public static File getConfigDir() {
        File dir = new File(Minecraft.getMinecraft().mcDataDir, "config");
        return new File(dir, CONFIG_DIR_NAME);
    }

    private static File getConfigFile(String id) {
        return new File(getConfigDir(), id + EXTENSION);
    }

    public static String getActiveConfigId() {
        return activeConfigId;
    }

    public static String getActiveConfigName() {
        return activeConfigName == null || activeConfigName.trim().isEmpty()
                ? DEFAULT_CONFIG_NAME : activeConfigName;
    }

    /** Returns the cached list of saved configurations, sorted by creation order. */
    public static List<ConfigEntry> listConfigs() {
        return Collections.unmodifiableList(CONFIG_CACHE);
    }

    /** True while a configuration is being applied (changes must not mark it dirty). */
    public static boolean isLoading() {
        return loading;
    }

    /** Called by every module/setting change. The save itself happens on the autosave tick. */
    public static void markDirty() {
        if (!loading) {
            dirty = true;
        }
    }

    /** CrossSine-style alias used by settings and modules. */
    public static void smartSave() {
        markDirty();
    }

    public static boolean isDirty() {
        return dirty;
    }

    /** Saves the active config when something changed, at most once per interval. */
    public static void autoSaveTick() {
        if (!dirty || loading) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastAutoSaveMs < AUTO_SAVE_INTERVAL_MS) {
            return;
        }
        lastAutoSaveMs = now;
        save();
    }

    /** Saves pending changes immediately (used when the GUI closes and on shutdown). */
    public static void flush() {
        if (dirty && !loading) {
            save();
        }
    }

    /** Re-scans the configuration directory, e.g. after files were added by hand. */
    public static void refreshConfigs() {
        refreshConfigList();
    }

    public static void load() {
        File mainFile = getConfigFile();
        boolean mainExisted = mainFile.isFile();
        Properties mainProperties = new Properties();
        if (mainExisted) {
            readProperties(mainFile, mainProperties);
        }
        captureDefaults();

        refreshConfigList();
        boolean needsSave = !mainExisted;
        loading = true;
        try {
            if (CONFIG_CACHE.isEmpty()) {
                activeConfigId = nextConfigId();
                activeConfigName = DEFAULT_CONFIG_NAME;
                applyModuleProperties(mainProperties, true);
                needsSave = true;
            } else {
                String wanted = mainProperties.getProperty("config.active", "");
                ConfigEntry chosen = null;
                for (ConfigEntry entry : CONFIG_CACHE) {
                    if (entry.getId().equals(wanted)) {
                        chosen = entry;
                        break;
                    }
                }
                if (chosen == null) {
                    chosen = CONFIG_CACHE.get(0);
                    needsSave = true;
                }
                activeConfigId = chosen.getId();
                activeConfigName = chosen.getName();
                Properties configProperties = new Properties();
                readProperties(getConfigFile(activeConfigId), configProperties);
                applyModuleProperties(configProperties, true);
            }
        } finally {
            loading = false;
        }

        if (needsSave) {
            save();
        }
        dirty = false;
        refreshConfigList();
        LOGGER.info("[BedClub] Loaded config: {} (active={}, configs={}, modules={})",
                mainFile.getAbsolutePath(), getActiveConfigName(), CONFIG_CACHE.size(),
                ModuleManager.getModules().size());
    }

    /** Saves the active configuration and global options immediately. */
    public static void save() {
        if (activeConfigId == null || activeConfigId.isEmpty()) {
            activeConfigId = nextConfigId();
            if (activeConfigName == null || activeConfigName.trim().isEmpty()) {
                activeConfigName = DEFAULT_CONFIG_NAME;
            }
        }
        saveActiveConfig();
        saveMain();
        dirty = false;
        lastAutoSaveMs = System.currentTimeMillis();
    }

    private static void saveActiveConfig() {
        Properties properties = new Properties();
        properties.setProperty("config.version", "1");
        properties.setProperty("config.name", getActiveConfigName());
        writeModuleProperties(properties);
        storeProperties(getConfigFile(activeConfigId), properties,
                "BedClub configuration: " + getActiveConfigName());
    }

    private static void saveMain() {
        Properties properties = new Properties();
        properties.setProperty("config.version", "1");
        properties.setProperty("config.active", activeConfigId);
        storeProperties(getConfigFile(), properties, "BedClub configuration");
    }

    /**
     * Creates a new configuration from the current module states and makes it
     * active. Returns false when the name is empty, invalid or already used.
     */
    public static boolean createConfig(String rawName) {
        String name = normalizeConfigName(rawName);
        if (name == null) {
            return false;
        }
        refreshConfigList();
        for (ConfigEntry entry : CONFIG_CACHE) {
            if (entry.getName().equalsIgnoreCase(name)) {
                return false;
            }
        }
        saveActiveConfig();
        String id = nextConfigId();
        activeConfigId = id;
        activeConfigName = name;
        save();
        refreshConfigList();
        LOGGER.info("[BedClub] Created config: {} ({})", name, id);
        return true;
    }

    /** Saves the current configuration and switches to the selected one. */
    public static boolean selectConfig(String id) {
        if (id == null || id.isEmpty()) {
            return false;
        }
        refreshConfigList();
        ConfigEntry target = null;
        for (ConfigEntry entry : CONFIG_CACHE) {
            if (entry.getId().equals(id)) {
                target = entry;
                break;
            }
        }
        if (target == null) {
            return false;
        }
        if (id.equals(activeConfigId)) {
            return true;
        }
        saveActiveConfig();
        activeConfigId = target.getId();
        activeConfigName = target.getName();
        Properties properties = new Properties();
        readProperties(getConfigFile(activeConfigId), properties);
        loading = true;
        try {
            applyModuleProperties(properties, true);
        } finally {
            loading = false;
        }
        save();
        LOGGER.info("[BedClub] Selected config: {}", activeConfigName);
        return true;
    }

    /** Trims and validates a config name; returns null when nothing is left. */
    public static String normalizeConfigName(String rawName) {
        if (rawName == null) {
            return null;
        }
        StringBuilder builder = new StringBuilder();
        boolean lastSpace = false;
        for (int i = 0; i < rawName.length() && builder.length() < MAX_CONFIG_NAME_LENGTH; i++) {
            char ch = rawName.charAt(i);
            if (ch < 32 || ch == 127 || ch == '\u00a7') {
                continue;
            }
            if (ch == ' ') {
                if (builder.length() == 0 || lastSpace) {
                    continue;
                }
                lastSpace = true;
                builder.append(' ');
            } else {
                lastSpace = false;
                builder.append(ch);
            }
        }
        int length = builder.length();
        while (length > 0 && builder.charAt(length - 1) == ' ') {
            length--;
        }
        builder.setLength(length);
        return length == 0 ? null : builder.toString();
    }

    private static void refreshConfigList() {
        List<ConfigEntry> entries = new ArrayList<ConfigEntry>();
        File[] files = getConfigDir().listFiles();
        if (files != null) {
            for (File file : files) {
                if (!file.isFile()) {
                    continue;
                }
                String fileName = file.getName();
                if (!fileName.endsWith(EXTENSION)) {
                    continue;
                }
                String id = fileName.substring(0, fileName.length() - EXTENSION.length());
                if (id.isEmpty()) {
                    continue;
                }
                Properties properties = new Properties();
                readProperties(file, properties);
                String name = properties.getProperty("config.name", id);
                if (name == null || name.trim().isEmpty()) {
                    name = id;
                }
                entries.add(new ConfigEntry(id, name.trim()));
            }
        }
        Collections.sort(entries, CONFIG_COMPARATOR);
        CONFIG_CACHE.clear();
        CONFIG_CACHE.addAll(entries);
    }

    private static int configNumber(String id) {
        if (id == null || !id.startsWith("config-")) {
            return 0;
        }
        try {
            return Integer.parseInt(id.substring("config-".length()));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static String nextConfigId() {
        int max = 0;
        File[] files = getConfigDir().listFiles();
        if (files != null) {
            for (File file : files) {
                String name = file.getName();
                if (!name.endsWith(EXTENSION)) {
                    continue;
                }
                int number = configNumber(name.substring(0, name.length() - EXTENSION.length()));
                if (number > max) {
                    max = number;
                }
            }
        }
        String id;
        do {
            max++;
            id = "config-" + max;
        } while (getConfigFile(id).exists());
        return id;
    }

    private static void captureDefaults() {
        if (defaultsCaptured) {
            return;
        }
        for (Module module : ModuleManager.getModules()) {
            DEFAULT_ENABLED.put(module, module.isEnabled());
            for (Setting setting : module.getSettings()) {
                if (setting instanceof BoolSetting) {
                    DEFAULT_BOOLS.put(setting, ((BoolSetting) setting).getValue());
                } else if (setting instanceof NumberSetting) {
                    DEFAULT_NUMBERS.put(setting, ((NumberSetting) setting).getValue());
                } else if (setting instanceof ModeSetting) {
                    DEFAULT_MODES.put(setting, ((ModeSetting) setting).getValue());
                }
            }
        }
        defaultsCaptured = true;
    }

    private static void applyModuleProperties(Properties properties, boolean resetToDefaults) {
        if (resetToDefaults) {
            for (Module module : ModuleManager.getModules()) {
                Boolean defaultEnabled = DEFAULT_ENABLED.get(module);
                module.setEnabled(defaultEnabled != null && defaultEnabled.booleanValue());
            }
            for (Module module : ModuleManager.getModules()) {
                for (Setting setting : module.getSettings()) {
                    if (setting instanceof BoolSetting) {
                        Boolean value = DEFAULT_BOOLS.get(setting);
                        ((BoolSetting) setting).setValue(value != null && value.booleanValue());
                    } else if (setting instanceof NumberSetting) {
                        Double value = DEFAULT_NUMBERS.get(setting);
                        if (value != null) {
                            ((NumberSetting) setting).setValue(value.doubleValue());
                        }
                    } else if (setting instanceof ModeSetting) {
                        String value = DEFAULT_MODES.get(setting);
                        if (value != null) {
                            ((ModeSetting) setting).setValue(value);
                        }
                    }
                }
            }
        }

        for (Module module : ModuleManager.getModules()) {
            String prefix = "module." + module.getName() + ".";
            for (Setting setting : module.getSettings()) {
                String value = properties.getProperty(prefix + setting.getName());
                if (value == null) {
                    continue;
                }
                if (setting instanceof BoolSetting) {
                    ((BoolSetting) setting).setValue(Boolean.parseBoolean(value));
                } else if (setting instanceof NumberSetting) {
                    try {
                        ((NumberSetting) setting).setValue(Double.parseDouble(value));
                    } catch (NumberFormatException ignored) {
                    }
                } else if (setting instanceof ModeSetting) {
                    ((ModeSetting) setting).setValue(value);
                }
            }
        }

        for (Module module : ModuleManager.getModules()) {
            String enabledValue = properties.getProperty("module." + module.getName() + ".enabled");
            if (enabledValue != null) {
                module.setEnabled(Boolean.parseBoolean(enabledValue));
            }
        }
    }

    private static void writeModuleProperties(Properties properties) {
        for (Module module : ModuleManager.getModules()) {
            String prefix = "module." + module.getName() + ".";
            properties.setProperty(prefix + "enabled", String.valueOf(module.isEnabled()));
            for (Setting setting : module.getSettings()) {
                if (setting instanceof BoolSetting) {
                    properties.setProperty(prefix + setting.getName(),
                            String.valueOf(((BoolSetting) setting).getValue()));
                } else if (setting instanceof NumberSetting) {
                    properties.setProperty(prefix + setting.getName(),
                            String.valueOf(((NumberSetting) setting).getValue()));
                } else if (setting instanceof ModeSetting) {
                    properties.setProperty(prefix + setting.getName(),
                            ((ModeSetting) setting).getValue());
                }
            }
        }
    }

    private static void readProperties(File file, Properties properties) {
        if (file == null || !file.isFile()) {
            return;
        }
        InputStream input = null;
        try {
            input = new FileInputStream(file);
            properties.load(input);
        } catch (Exception exception) {
            LOGGER.warn("[BedClub] Could not read config {}: {}", file, exception.toString());
        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static void storeProperties(File file, Properties properties, String comment) {
        OutputStream output = null;
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            output = new FileOutputStream(file);
            properties.store(output, comment);
        } catch (Exception exception) {
            LOGGER.warn("[BedClub] Could not save config {}: {}", file, exception.toString());
        } finally {
            if (output != null) {
                try {
                    output.close();
                } catch (Exception ignored) {
                }
            }
        }
    }
}
