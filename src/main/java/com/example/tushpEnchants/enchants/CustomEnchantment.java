package com.example.tushpEnchants.enchants;

import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.enchantments.EnchantmentTarget;
import org.bukkit.entity.EntityCategory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@SuppressWarnings("deprecation")
public class CustomEnchantment extends Enchantment {

    private static final Map<String, CustomEnchantment> ENCHANTMENTS = new HashMap<>();
    private static boolean registered = false;

    public static CustomEnchantment STUPOR;
    public static CustomEnchantment SNIPER;
    public static CustomEnchantment OXIDATION;
    public static CustomEnchantment PINGER;
    public static CustomEnchantment BULLDOZER;
    public static CustomEnchantment AUTO_SMELT;
    public static CustomEnchantment VAMPIRISM;
    public static CustomEnchantment DETECTION;
    public static CustomEnchantment LUMBERJACK;
    public static CustomEnchantment MAGNET;
    public static CustomEnchantment EXPERIENCED;
    public static CustomEnchantment EXPLOSIVE;
    public static CustomEnchantment POISON;
    public static CustomEnchantment MEGA_BULLDOZER;

    private final NamespacedKey key;
    private final String customName;
    private final int maxLevel;
    private final EnchantmentTarget target;
    private final boolean treasure;

    public CustomEnchantment(@NotNull NamespacedKey key, @NotNull String customName, int maxLevel,
                             @NotNull EnchantmentTarget target, boolean treasure) {
        this.key = key;
        this.customName = customName;
        this.maxLevel = maxLevel;
        this.target = target;
        this.treasure = treasure;
    }

    public static void registerAll() {
        if (registered) {
            return;
        }
        
        STUPOR = register("stupor", "Ступор", 3, EnchantmentTarget.WEAPON, false);
        SNIPER = register("sniper", "Снайпер", 3, EnchantmentTarget.BOW, false);
        OXIDATION = register("oxidation", "Окисление", 3, EnchantmentTarget.WEAPON, false);
        PINGER = register("pinger", "Пингер", 1, EnchantmentTarget.BREAKABLE, false);
        BULLDOZER = register("bulldozer", "Бульдозер", 2, EnchantmentTarget.TOOL, false);
        AUTO_SMELT = register("auto_smelt", "Авто-Плавка", 1, EnchantmentTarget.TOOL, false);
        VAMPIRISM = register("vampirism", "Вампиризм", 3, EnchantmentTarget.WEAPON, false);
        DETECTION = register("detection", "Детекция", 3, EnchantmentTarget.WEAPON, false);
        LUMBERJACK = register("lumberjack", "Дровосек", 3, EnchantmentTarget.TOOL, false);
        MAGNET = register("magnet", "Магнит", 1, EnchantmentTarget.ARMOR, false);
        EXPERIENCED = register("experienced", "Опытный", 3, EnchantmentTarget.BREAKABLE, false);
        EXPLOSIVE = register("explosive", "Подрывник", 3, EnchantmentTarget.BOW, false);
        POISON = register("poison", "Яд", 3, EnchantmentTarget.WEAPON, false);
        MEGA_BULLDOZER = register("mega_bulldozer", "Мега-Бульдозер", 1, EnchantmentTarget.TOOL, true);
        
        registered = true;
    }

    private static CustomEnchantment register(String id, String displayName, int maxLevel,
                                             EnchantmentTarget target, boolean treasure) {
        NamespacedKey key = new NamespacedKey("tushpenchants", id);
        CustomEnchantment enchantment = new CustomEnchantment(key, displayName, maxLevel, target, treasure);
        
        try {
            Field acceptingNewField = Enchantment.class.getDeclaredField("acceptingNew");
            acceptingNewField.setAccessible(true);
            acceptingNewField.set(null, true);
            
            Field byKeyField = Enchantment.class.getDeclaredField("byKey");
            byKeyField.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<NamespacedKey, Enchantment> byKey = (Map<NamespacedKey, Enchantment>) byKeyField.get(null);
            byKey.put(key, enchantment);
            
            Field byNameField = Enchantment.class.getDeclaredField("byName");
            byNameField.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<String, Enchantment> byName = (Map<String, Enchantment>) byNameField.get(null);
            byName.put(displayName, enchantment);
            
            acceptingNewField.set(null, false);
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        ENCHANTMENTS.put(id, enchantment);
        return enchantment;
    }

    public static CustomEnchantment getByKey(String key) {
        return ENCHANTMENTS.get(key);
    }

    public static Map<String, CustomEnchantment> getAllCustomEnchantments() {
        return new HashMap<>(ENCHANTMENTS);
    }

    @NotNull
    @Override
    public NamespacedKey getKey() {
        return key;
    }

    @NotNull
    @Override
    public String getName() {
        return customName;
    }

    @Override
    public int getMaxLevel() {
        return maxLevel;
    }

    @Override
    public int getStartLevel() {
        return 1;
    }

    @NotNull
    @Override
    public EnchantmentTarget getItemTarget() {
        return target;
    }

    @Override
    public boolean isTreasure() {
        return treasure;
    }

    @Override
    public boolean isCursed() {
        return false;
    }

    @Override
    public boolean conflictsWith(@NotNull Enchantment other) {
        return false;
    }

    @Override
    public boolean canEnchantItem(@NotNull ItemStack item) {
        return target.includes(item);
    }

    @NotNull
    @Override
    public Set<EquipmentSlot> getActiveSlots() {
        return Set.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND);
    }

    @Override
    public float getDamageIncrease(int level, @NotNull EntityCategory entityCategory) {
        return 0;
    }

    @NotNull
    @Override
    public String translationKey() {
        return "enchantment.tushpenchants." + key.getKey();
    }

    @NotNull
    @Override
    public io.papermc.paper.enchantments.EnchantmentRarity getRarity() {
        return treasure ? io.papermc.paper.enchantments.EnchantmentRarity.VERY_RARE 
                        : io.papermc.paper.enchantments.EnchantmentRarity.RARE;
    }

    @Override
    public int getMinModifiedCost(int level) {
        return 1 + level * 10;
    }

    @Override
    public int getMaxModifiedCost(int level) {
        return getMinModifiedCost(level) + 50;
    }

    @Override
    public boolean isDiscoverable() {
        return !treasure;
    }

    @Override
    public boolean isTradeable() {
        return true;
    }

    @NotNull
    @Override
    public Component displayName(int level) {
        return Component.text(customName + (level > 1 ? " " + level : ""));
    }

    @NotNull
    @Override
    public String getTranslationKey() {
        return translationKey();
    }

    public String getCustomName() {
        return customName;
    }

    public String getId() {
        return key.getKey();
    }
}
