package com.hypixel.hytale.server.plugin;

import java.io.File;
import java.util.logging.Logger;

/**
 * Mock API for compile-time. Excluded from final jar to prevent ClassCastExceptions.
 */
public abstract class JavaPlugin {
    
    private final Logger logger;
    private final File dataFolder;

    public JavaPlugin() {
        this.logger = Logger.getLogger("PluginLogger");
        this.dataFolder = new File("plugins/plugin_data");
    }

    public abstract void onEnable();
    public abstract void onDisable();

    public File getDataFolder() {
        return dataFolder;
    }

    public Logger getLogger() {
        return logger;
    }
}
