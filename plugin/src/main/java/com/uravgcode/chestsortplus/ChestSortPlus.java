package com.uravgcode.chestsortplus;

import com.uravgcode.chestsortplus.command.AutoDepositCommand;
import com.uravgcode.chestsortplus.command.ChestSortCommand;
import com.uravgcode.chestsortplus.comparator.ItemComparator;
import com.uravgcode.chestsortplus.comparator.MaterialComparator;
import com.uravgcode.chestsortplus.config.CategoryManager;
import com.uravgcode.chestsortplus.config.LanguageManager;
import com.uravgcode.chestsortplus.inventory.InventorySorter;
import com.uravgcode.chestsortplus.listener.DoubleClickListener;
import com.uravgcode.chestsortplus.listener.InventoryListener;
import com.uravgcode.chestsortplus.listener.QuickTransferListener;
import com.uravgcode.chestsortplus.update.ConfigUpdater;
import com.uravgcode.chestsortplus.update.UpdateChecker;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

@NullMarked
public class ChestSortPlus extends JavaPlugin implements Listener {
    private static @Nullable ChestSortPlus instance = null;

    private final ConfigUpdater configUpdater;
    private final CategoryManager categoryManager;
    private final LanguageManager languageManager;

    private final DoubleClickListener doubleClickListener;
    private final InventoryListener inventoryListener;
    private final QuickTransferListener quickTransferListener;

    public static ChestSortPlus instance() {
        return Objects.requireNonNull(instance, "plugin not initialized");
    }

    public ChestSortPlus() {
        this.configUpdater = new ConfigUpdater(this);
        this.categoryManager = new CategoryManager(this);
        this.languageManager = new LanguageManager(this);

        this.doubleClickListener = new DoubleClickListener();
        this.inventoryListener = new InventoryListener();
        this.quickTransferListener = new QuickTransferListener(doubleClickListener);
    }

    @Override
    public void onLoad() {
        instance = this;
    }

    @Override
    public void onEnable() {
        // Register through the plugin lifecycle manager so Paper registers the
        // command as part of the enabled plugin's command lifecycle.
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, commands -> {
            commands.registrar().register(new ChestSortCommand().build());
            final var autoDepositCommand = new AutoDepositCommand();
            commands.registrar().register(autoDepositCommand.build("AutoDeposit"));
            commands.registrar().register(autoDepositCommand.build("autodeposit"));
        });

        final var pluginManager = getServer().getPluginManager();
        pluginManager.registerEvents(this, this);
        pluginManager.registerEvents(doubleClickListener, this);
        pluginManager.registerEvents(inventoryListener, this);
        pluginManager.registerEvents(quickTransferListener, this);
        reload();
    }

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        if (event.getType() != ServerLoadEvent.LoadType.STARTUP) return;
        if (!getConfig().getBoolean("updates.check", true)) return;
        UpdateChecker.checkForUpdate(getComponentLogger());
    }

    public void reload() {
        saveDefaultConfig();
        reloadConfig();
        configUpdater.updateConfig();
        languageManager.reload();

        final var categories = categoryManager.loadCategories();
        final var materialComparator = new MaterialComparator(categories);
        final var itemComparator = new ItemComparator(materialComparator);
        final var inventorySorter = new InventorySorter(itemComparator);
        inventoryListener.setInventorySorter(inventorySorter);
    }

    public LanguageManager language() {
        return languageManager;
    }
}
