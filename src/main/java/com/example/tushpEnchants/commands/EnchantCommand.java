package com.example.tushpEnchants.commands;

import com.example.tushpEnchants.enchants.CustomEnchantment;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class EnchantCommand implements CommandExecutor, TabCompleter {

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cЭту команду может использовать только игрок!");
            return true;
        }

        if (!player.hasPermission("tenchant.use")) {
            player.sendMessage("§cУ вас нет прав на использование этой команды!");
            return true;
        }

        if (args.length < 2) {
            player.sendMessage("§cИспользование: /tenchant <book|item> <зачарование> [уровень]");
            return true;
        }

        String type = args[0].toLowerCase();
        String enchantId = args[1].toLowerCase();
        
        CustomEnchantment enchantment = CustomEnchantment.getByKey(enchantId);
        if (enchantment == null) {
            player.sendMessage("§cЗачарование не найдено: " + enchantId);
            player.sendMessage("§eДоступные зачарования: " + 
                CustomEnchantment.getAllCustomEnchantments().keySet().stream()
                    .collect(Collectors.joining(", ")));
            return true;
        }

        int level = 1;
        if (args.length >= 3) {
            try {
                level = Integer.parseInt(args[2]);
                if (level < 1 || level > enchantment.getMaxLevel()) {
                    player.sendMessage("§cУровень должен быть от 1 до " + enchantment.getMaxLevel());
                    return true;
                }
            } catch (NumberFormatException e) {
                player.sendMessage("§cНеверный формат уровня!");
                return true;
            }
        }

        switch (type) {
            case "book" -> {
                if (!player.hasPermission("tenchant.book")) {
                    player.sendMessage("§cУ вас нет прав на создание зачарованных книг!");
                    return true;
                }
                giveEnchantedBook(player, enchantment, level);
            }
            case "item" -> {
                if (!player.hasPermission("tenchant.item")) {
                    player.sendMessage("§cУ вас нет прав на зачарование предметов!");
                    return true;
                }
                enchantHeldItem(player, enchantment, level);
            }
            default -> {
                player.sendMessage("§cИспользование: /tenchant <book|item> <зачарование> [уровень]");
                return true;
            }
        }

        return true;
    }

    private void giveEnchantedBook(Player player, CustomEnchantment enchantment, int level) {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        EnchantmentStorageMeta meta = (EnchantmentStorageMeta) book.getItemMeta();
        
        if (meta != null) {
            meta.addStoredEnchant(enchantment, level, true);
            book.setItemMeta(meta);
        }

        player.getInventory().addItem(book);
        player.sendMessage("§aВы получили зачарованную книгу: §e" + enchantment.getCustomName() + " " + level);
    }

    private void enchantHeldItem(Player player, CustomEnchantment enchantment, int level) {
        ItemStack item = player.getInventory().getItemInMainHand();

        if (item.getType() == Material.AIR) {
            player.sendMessage("§cВозьмите предмет в руку!");
            return;
        }

        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.addEnchant(enchantment, level, true);
            item.setItemMeta(meta);
            player.sendMessage("§aПредмет зачарован: §e" + enchantment.getCustomName() + " " + level);
        } else {
            player.sendMessage("§cНе удалось зачаровать предмет!");
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            completions.add("book");
            completions.add("item");
        } else if (args.length == 2) {
            completions.addAll(CustomEnchantment.getAllCustomEnchantments().keySet());
        } else if (args.length == 3) {
            String enchantId = args[1].toLowerCase();
            CustomEnchantment enchantment = CustomEnchantment.getByKey(enchantId);
            if (enchantment != null) {
                for (int i = 1; i <= enchantment.getMaxLevel(); i++) {
                    completions.add(String.valueOf(i));
                }
            }
        }

        return completions.stream()
                .filter(s -> s.toLowerCase().startsWith(args[args.length - 1].toLowerCase()))
                .collect(Collectors.toList());
    }
}
