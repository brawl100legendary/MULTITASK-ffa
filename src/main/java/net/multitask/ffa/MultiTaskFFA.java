package net.multitask.ffa;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class MultiTaskFFA extends JavaPlugin {

    private static MultiTaskFFA instance;
    private Keys keys;
    private CoinManager coinManager;
    private ItemFactory itemFactory;
    private KitManager kitManager;
    private RotationManager rotationManager;
    private ShopManager shopManager;
    private SkinApplier skinApplier;
    private NpcManager npcManager;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        this.keys = new Keys(this);
        this.coinManager = new CoinManager(this);
        this.itemFactory = new ItemFactory(this);
        this.kitManager = new KitManager(this, this.itemFactory);
        this.rotationManager = new RotationManager(this, this.kitManager);
        this.shopManager = new ShopManager(this, this.itemFactory, this.coinManager);
        this.skinApplier = new SkinApplier(this);
        this.npcManager = new NpcManager(this, this.skinApplier);

        var pm = getServer().getPluginManager();
        pm.registerEvents(this.shopManager, this);
        pm.registerEvents(new NpcListener(this, this.npcManager, this.shopManager), this);
        pm.registerEvents(new GameListener(
                this,
                this.itemFactory,
                this.coinManager,
                this.kitManager,
                this.rotationManager
        ), this);

        FfaCommand commandExecutor = new FfaCommand(
                this,
                this.coinManager,
                this.kitManager,
                this.rotationManager,
                this.shopManager,
                this.npcManager
        );

        PluginCommand ffaCmd = getCommand("ffa");
        if (ffaCmd != null) {
            ffaCmd.setExecutor(commandExecutor);
            ffaCmd.setTabCompleter(commandExecutor);
        }

        PluginCommand shopCmd = getCommand("shop");
        if (shopCmd != null) {
            shopCmd.setExecutor(commandExecutor);
        }

        getLogger().info("MultiTaskFFA enabled!");
    }

    @Override
    public void onDisable() {
        if (this.rotationManager != null) {
            this.rotationManager.stopCycleTask();
        }
        if (this.npcManager != null) {
            this.npcManager.removeSpawnedEntities();
        }
        if (this.coinManager != null) {
            this.coinManager.save();
        }
        getLogger().info("MultiTaskFFA disabled!");
    }

    public static MultiTaskFFA getInstance() {
        return instance;
    }

    public Keys getKeys() {
        return keys;
    }

    public CoinManager getCoinManager() {
        return coinManager;
    }

    public ItemFactory getItemFactory() {
        return itemFactory;
    }

    public KitManager getKitManager() {
        return kitManager;
    }

    public RotationManager getRotationManager() {
        return rotationManager;
    }

    public ShopManager getShopManager() {
        return shopManager;
    }

    public NpcManager getNpcManager() {
        return npcManager;
    }
}
