package com.example.tushpEnchants.listeners;

import com.example.tushpEnchants.TushpEnchants;
import com.example.tushpEnchants.enchants.CustomEnchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Map;
import java.util.Random;

public class EnchantmentTableListener implements Listener {

    private final TushpEnchants plugin;
    private final Random random = new Random();

    public EnchantmentTableListener(TushpEnchants plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEnchantItem(EnchantItemEvent event) {
        ItemStack item = event.getItem();
        
        // Проходим по всем кастомным зачарованиям
        for (Map.Entry<String, CustomEnchantment> entry : CustomEnchantment.getAllCustomEnchantments().entrySet()) {
            String enchantId = entry.getKey();
            CustomEnchantment enchantment = entry.getValue();
            
            // Мега-Бульдозер можно получить только командой
            if (enchantment.isTreasure()) {
                continue;
            }
            
            // Проверяем шанс из конфига
            double chance = plugin.getConfig().getDouble("enchantment-chances." + enchantId, 0.0);
            
            if (chance <= 0) {
                continue;
            }
            
            // Проверяем шанс выпадения
            if (random.nextDouble() * 100 < chance) {
                // Случайный уровень от 1 до максимального
                int level = random.nextInt(enchantment.getMaxLevel()) + 1;
                
                ItemMeta meta = item.getItemMeta();
                if (meta != null) {
                    meta.addEnchant(enchantment, level, true);
                    item.setItemMeta(meta);
                }
            }
        }
    }
}
