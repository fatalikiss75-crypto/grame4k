package com.example.tushpEnchants;

import com.example.tushpEnchants.commands.EnchantCommand;
import com.example.tushpEnchants.enchants.CustomEnchantment;
import com.example.tushpEnchants.listeners.EnchantmentTableListener;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

public class TushpEnchants extends JavaPlugin {

    private static TushpEnchants instance;

    @Override
    public void onEnable() {
        instance = this;

        // Сохраняем дефолтный конфиг
        saveDefaultConfig();

        // Регистрируем кастомные зачарования
        CustomEnchantment.registerAll();

        // Регистрируем команды
        EnchantCommand enchantCommand = new EnchantCommand();
        Objects.requireNonNull(getCommand("tenchant")).setExecutor(enchantCommand);
        Objects.requireNonNull(getCommand("tenchant")).setTabCompleter(enchantCommand);

        // Регистрируем слушатели
        getServer().getPluginManager().registerEvents(new EnchantmentTableListener(this), this);

        getLogger().info("TushpEnchants включён!");
    }

    @Override
    public void onDisable() {
        getLogger().info("TushpEnchants выключен!");
    }

    public static TushpEnchants getInstance() {
        return instance;
    }
}
