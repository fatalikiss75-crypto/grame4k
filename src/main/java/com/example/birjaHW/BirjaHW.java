package com.example.birjaHW;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.OfflinePlayer;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.ChatColor;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

public final class BirjaHW extends JavaPlugin implements CommandExecutor, Listener {
    private Economy economy = null;
    private File ordersFile;
    private FileConfiguration ordersConfig;
    private Map<UUID, Order> activeOrders = new HashMap<>();
    private Map<UUID, String> menuType = new HashMap<>();
    private ItemStack customOrderItem = null;
    private Map<UUID, PurchaseSession> purchaseSessions = new HashMap<>();
    private NamespacedKey orderKey;

    private static class PurchaseSession {
        UUID orderId;
        double amount;

        PurchaseSession(UUID orderId, double amount) {
            this.orderId = orderId;
            this.amount = amount;
        }
    }

    @Override
    public void onEnable() {
        if (!setupEconomy()) {
            getLogger().severe("Vault не найден! Плагин отключён.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        saveDefaultConfig();
        setupOrdersFile();
        loadOrders();
        loadCustomItem();
        orderKey = new NamespacedKey(this, "order_id");

        getCommand("birja").setExecutor(this);
        getCommand("praims").setExecutor(new AdminCommands(this));

        getServer().getPluginManager().registerEvents(this, this);
        startAutoRefresh();

        getLogger().info("Биржа Праймов успешно загружена!");
    }

    @Override
    public void onDisable() {
        saveOrders();
    }

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) return false;
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) return false;
        economy = rsp.getProvider();
        return economy != null;
    }

    private void setupOrdersFile() {
        ordersFile = new File(getDataFolder(), "orders.yml");
        if (!ordersFile.exists()) {
            try { ordersFile.createNewFile(); } catch (IOException e) { e.printStackTrace(); }
        }
        ordersConfig = YamlConfiguration.loadConfiguration(ordersFile);
    }

    private void loadOrders() {
        activeOrders.clear();
        if (ordersConfig.contains("orders")) {
            for (String key : ordersConfig.getConfigurationSection("orders").getKeys(false)) {
                try {
                    String path = "orders." + key;
                    UUID owner = UUID.fromString(ordersConfig.getString(path + ".owner"));
                    OrderType type = OrderType.valueOf(ordersConfig.getString(path + ".type"));
                    double amount = ordersConfig.getDouble(path + ".amount");
                    double rate = ordersConfig.getDouble(path + ".rate");
                    long timestamp = ordersConfig.getLong(path + ".timestamp", System.currentTimeMillis());
                    activeOrders.put(UUID.fromString(key), new Order(owner, type, amount, rate, timestamp));
                } catch (Exception e) { getLogger().warning("Ошибка загрузки заявки: " + key); }
            }
        }
    }

    private void saveOrders() {
        ordersConfig.set("orders", null);
        for (Map.Entry<UUID, Order> entry : activeOrders.entrySet()) {
            String path = "orders." + entry.getKey().toString();
            Order order = entry.getValue();
            ordersConfig.set(path + ".owner", order.owner.toString());
            ordersConfig.set(path + ".type", order.type.name());
            ordersConfig.set(path + ".amount", order.amount);
            ordersConfig.set(path + ".rate", order.rate);
            ordersConfig.set(path + ".timestamp", order.timestamp);
        }
        try { ordersConfig.save(ordersFile); } catch (IOException e) { e.printStackTrace(); }
    }

    private void startAutoRefresh() {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if ("MAIN".equals(menuType.get(player.getUniqueId()))) refreshMainMenu(player);
                }
            }
        }.runTaskTimer(this, 40L, 40L);
    }

    private void loadCustomItem() {
        if (getConfig().contains("custom-order-item")) {
            customOrderItem = getConfig().getItemStack("custom-order-item");
        }
    }

    private void saveCustomItem() {
        getConfig().set("custom-order-item", customOrderItem);
        saveConfig();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cТолько для игроков!");
            return true;
        }
        if (args.length > 0) {
            if (args[0].equalsIgnoreCase("reload") && player.hasPermission("birja.admin")) {
                loadOrders();
                player.sendMessage("§a✓ Перезагружено!");
                return true;
            }
            if (args[0].equalsIgnoreCase("sethead") && player.hasPermission("birja.admin")) {
                ItemStack item = player.getInventory().getItemInMainHand();
                if (item.getType() == Material.AIR) {
                    player.sendMessage("§cВозьмите предмет в руку!");
                    return true;
                }
                customOrderItem = item.clone();
                customOrderItem.setAmount(1);
                saveCustomItem();
                player.sendMessage("§a✓ Предмет установлен!");
                return true;
            }
        }
        openMainMenu(player);
        return true;
    }

    private void openMainMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54, "§6§lБиржа Праймов");
        fillMainMenu(inv, player);
        menuType.put(player.getUniqueId(), "MAIN");
        player.openInventory(inv);
    }

    private void refreshMainMenu(Player player) {
        if (player.getOpenInventory().getTopInventory().getSize() == 54) {
            fillMainMenu(player.getOpenInventory().getTopInventory(), player);
        }
    }

    private void fillMainMenu(Inventory inv, Player player) {
        fillOrdersDisplay(inv, player);
        for (int i = 36; i < 45; i++) inv.setItem(i, createItem(Material.ORANGE_STAINED_GLASS_PANE, " "));

        double praims = getPraims(player);
        double money = economy.getBalance(player);
        double rate = calculateRate();

        inv.setItem(45, createItem(Material.ENDER_CHEST, "§e§lМои заявки", "§7Активных заявок: §e" + getPlayerOrdersCount(player), "", "§eНажмите для управления"));
        inv.setItem(46, createItem(Material.GRAY_STAINED_GLASS_PANE, " "));
        inv.setItem(47, createItem(Material.GRAY_STAINED_GLASS_PANE, " "));
        inv.setItem(48, createItem(Material.GOLD_BLOCK, "§a§lПродать праймы", "§7Создать заявку на продажу", "§7Баланс: §e" + formatNumber(praims), "", "§aНажмите для создания"));
        inv.setItem(49, createItem(Material.NETHER_STAR, "§6§lТекущий курс", "§e" + formatNumber(rate) + " монеток §7= §a1 прайм", "", "§7Базовый: §f" + formatNumber(getConfig().getDouble("base-rate"))));
        inv.setItem(50, createItem(Material.DIAMOND_BLOCK, "§b§lКупить праймы", "§7Создать заявку на покупку", "§7Баланс: §b" + formatNumber(money), "", "§bНажмите для создания"));
        inv.setItem(51, createItem(Material.GRAY_STAINED_GLASS_PANE, " "));
        inv.setItem(52, createItem(Material.GRAY_STAINED_GLASS_PANE, " "));
        inv.setItem(53, createItem(Material.BARRIER, "§c§lЗакрыть"));
    }

    private void fillOrdersDisplay(Inventory inv, Player player) {
        for (int i = 0; i < 36; i++) inv.setItem(i, null);
        List<Map.Entry<UUID, Order>> orders = activeOrders.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue().timestamp, a.getValue().timestamp))
                .limit(36).collect(Collectors.toList());

        int slot = 0;
        for (Map.Entry<UUID, Order> entry : orders) {
            Order order = entry.getValue();
            boolean isMyOrder = order.owner.equals(player.getUniqueId());
            ItemStack item = isMyOrder ? new ItemStack(Material.ENCHANTED_GOLDEN_APPLE) : (customOrderItem != null ? customOrderItem.clone() : new ItemStack(order.type == OrderType.SELL ? Material.WRITABLE_BOOK : Material.ENCHANTED_BOOK));
            ItemMeta meta = item.getItemMeta();
            meta.setDisplayName((order.type == OrderType.SELL ? "§a§l" : "§b§l") + "Заявка #" + (slot + 1));
            List<String> lore = new ArrayList<>();
            lore.add("§7Игрок: " + (isMyOrder ? "§6" : "§f") + (Bukkit.getPlayer(order.owner) != null ? Bukkit.getPlayer(order.owner).getName() : "§7Offline"));
            lore.add("§7Тип: " + (order.type == OrderType.SELL ? "§aПродажа" : "§bПокупка"));
            lore.add("");
            lore.add((order.type == OrderType.SELL ? "§7Продаёт: §a" : "§7Покупает: §a") + formatNumber(order.amount) + " праймов");
            lore.add((order.type == OrderType.SELL ? "§7Получит: §b" : "§7Платит: §b") + formatNumber(order.amount * order.rate) + " монеток");
            lore.add("");
            lore.add("§7Курс: §e" + formatNumber(order.rate) + " монеток за 1");
            lore.add("");
            lore.add(isMyOrder ? "§e§lЭто ваша заявка!" : "§b§lНажмите для сделки");
            meta.setLore(lore);
            meta.getPersistentDataContainer().set(orderKey, PersistentDataType.STRING, entry.getKey().toString());
            item.setItemMeta(meta);
            item.setAmount(Math.max(1, (int)Math.min(64, order.amount / 100))); // Scaled for visibility
            inv.setItem(slot++, item);
        }
        for (int i = slot; i < 36; i++) inv.setItem(i, createItem(Material.GRAY_STAINED_GLASS_PANE, " "));
    }

    private void openPurchaseMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 45, "§b§lПокупка праймов");
        for (int i = 0; i < 45; i++) inv.setItem(i, createItem(Material.CYAN_STAINED_GLASS_PANE, " "));
        for (int i = 0; i < 9; i++) inv.setItem(i, createItem(Material.BLUE_STAINED_GLASS_PANE, " "));
        for (int i = 36; i < 45; i++) inv.setItem(i, createItem(Material.BLUE_STAINED_GLASS_PANE, " "));
        double rate = calculateRate();
        double[] amounts = {1, 5, 10, 50, 100, 500};
        int[] slots = {19, 20, 21, 23, 24, 25};
        for (int i = 0; i < amounts.length; i++) inv.setItem(slots[i], createBuyAmountItem(amounts[i], rate, economy.getBalance(player)));
        inv.setItem(22, createItem(Material.NETHER_STAR, "§6§lКурс", "§e" + formatNumber(rate)));
        inv.setItem(40, createItem(Material.ARROW, "§c§lНазад"));
        menuType.put(player.getUniqueId(), "BUY");
        player.openInventory(inv);
    }

    private void openSellMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 45, "§a§lПродажа праймов");
        for (int i = 0; i < 45; i++) inv.setItem(i, createItem(Material.LIME_STAINED_GLASS_PANE, " "));
        for (int i = 0; i < 9; i++) inv.setItem(i, createItem(Material.GREEN_STAINED_GLASS_PANE, " "));
        for (int i = 36; i < 45; i++) inv.setItem(i, createItem(Material.GREEN_STAINED_GLASS_PANE, " "));
        double rate = calculateRate();
        double[] amounts = {1, 5, 10, 50, 100, 500};
        int[] slots = {19, 20, 21, 23, 24, 25};
        for (int i = 0; i < amounts.length; i++) inv.setItem(slots[i], createSellAmountItem(amounts[i], rate, getPraims(player)));
        inv.setItem(22, createItem(Material.NETHER_STAR, "§6§lКурс", "§e" + formatNumber(rate)));
        inv.setItem(40, createItem(Material.ARROW, "§c§lНазад"));
        menuType.put(player.getUniqueId(), "SELL");
        player.openInventory(inv);
    }

    private void openMyOrdersMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 36, "§e§lМои заявки");
        for (int i = 0; i < 36; i++) inv.setItem(i, createItem(Material.GRAY_STAINED_GLASS_PANE, " "));
        for (int i = 0; i < 9; i++) inv.setItem(i, createItem(Material.ORANGE_STAINED_GLASS_PANE, " "));
        for (int i = 27; i < 36; i++) inv.setItem(i, createItem(Material.ORANGE_STAINED_GLASS_PANE, " "));
        List<Map.Entry<UUID, Order>> mine = activeOrders.entrySet().stream().filter(e -> e.getValue().owner.equals(player.getUniqueId())).collect(Collectors.toList());
        int slot = 10;
        for (Map.Entry<UUID, Order> entry : mine) {
            if (slot >= 17 && slot < 19) slot = 19;
            if (slot >= 26) break;
            Order o = entry.getValue();
            ItemStack item = customOrderItem != null ? customOrderItem.clone() : new ItemStack(o.type == OrderType.SELL ? Material.WRITABLE_BOOK : Material.ENCHANTED_BOOK);
            ItemMeta m = item.getItemMeta();
            m.setDisplayName(o.type == OrderType.SELL ? "§a§lПродажа" : "§b§lПокупка");
            m.setLore(Arrays.asList("§7Кол-во: §e" + formatNumber(o.amount), "§7Курс: §e" + formatNumber(o.rate), "", "§c§lКлик для отмены"));
            item.setItemMeta(m);
            inv.setItem(slot++, item);
        }
        inv.setItem(31, createItem(Material.ARROW, "§c§lНазад"));
        menuType.put(player.getUniqueId(), "MY_ORDERS");
        player.openInventory(inv);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        String title = ChatColor.stripColor(e.getView().getTitle());
        if (!title.contains("ПРАЙМ") && !title.contains("БИРЖА") && !title.contains("ЗАЯВК") && !title.contains("СДЕЛКИ")) return;
        e.setCancelled(true);
        if (e.getClickedInventory() == null || e.getClickedInventory().equals(player.getInventory())) return;
        ItemStack item = e.getCurrentItem();
        if (item == null || item.getType() == Material.AIR) return;

        if (title.contains("КУПИТЬ")) handleBuyMenuClick(player, item);
        else if (title.contains("ПРОДАТЬ")) handleSellMenuClick(player, item);
        else if (title.contains("БИРЖА")) handleMainMenuClick(player, item);
        else if (title.contains("МОИ ЗАЯВКИ")) handleMyOrdersClick(player, item);
        else if (title.contains("СДЕЛКИ")) handlePartialTransactionClick(player, item);
    }

    private void handleMainMenuClick(Player player, ItemStack item) {
        if (item.getType() == Material.BARRIER) player.closeInventory();
        else if (item.getType() == Material.GOLD_BLOCK) openSellMenu(player);
        else if (item.getType() == Material.DIAMOND_BLOCK) openPurchaseMenu(player);
        else if (item.getType() == Material.ENDER_CHEST || item.getType() == Material.ENCHANTED_GOLDEN_APPLE) openMyOrdersMenu(player);
        else handleOrderClick(player, item);
    }

    private void handleBuyMenuClick(Player player, ItemStack item) {
        if (item.getType() == Material.ARROW) { openMainMenu(player); return; }
        if (!item.hasItemMeta() || !item.getItemMeta().hasDisplayName()) return;
        if (getPlayerOrdersCount(player) >= 1) { player.sendMessage("§cУ вас уже есть заявка!"); return; }
        try {
            double amt = parseFormattedNumber(ChatColor.stripColor(item.getItemMeta().getDisplayName()));
            double total = amt * calculateRate();
            if (economy.has(player, total)) {
                economy.withdrawPlayer(player, total);
                activeOrders.put(UUID.randomUUID(), new Order(player.getUniqueId(), OrderType.BUY, amt, calculateRate(), System.currentTimeMillis()));
                saveOrders();
                player.sendMessage("§a✓ Заявка на покупку создана!");
                openMainMenu(player);
            } else player.sendMessage("§cНедостаточно средств!");
        } catch (Exception ignored) {}
    }

    private void handleSellMenuClick(Player player, ItemStack item) {
        if (item.getType() == Material.ARROW) { openMainMenu(player); return; }
        if (!item.hasItemMeta() || !item.getItemMeta().hasDisplayName()) return;
        if (getPlayerOrdersCount(player) >= 1) { player.sendMessage("§cУ вас уже есть заявка!"); return; }
        try {
            double amt = parseFormattedNumber(ChatColor.stripColor(item.getItemMeta().getDisplayName()));
            if (takePraims(player, amt)) {
                activeOrders.put(UUID.randomUUID(), new Order(player.getUniqueId(), OrderType.SELL, amt, calculateRate(), System.currentTimeMillis()));
                saveOrders();
                player.sendMessage("§a✓ Заявка на продажу создана!");
                openMainMenu(player);
            } else player.sendMessage("§cНедостаточно праймов!");
        } catch (Exception ignored) {}
    }

    private void handleOrderClick(Player player, ItemStack item) {
        if (!item.hasItemMeta()) return;
        String idStr = item.getItemMeta().getPersistentDataContainer().get(orderKey, PersistentDataType.STRING);
        if (idStr == null) return;
        UUID id = UUID.fromString(idStr);
        Order o = activeOrders.get(id);
        if (o == null) return;
        if (o.owner.equals(player.getUniqueId())) { openMyOrdersMenu(player); return; }
        purchaseSessions.put(player.getUniqueId(), new PurchaseSession(id, 1.0));
        openPartialTransactionMenu(player);
    }

    private void openPartialTransactionMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 45, "§8Подтверждение сделки");
        for (int i = 0; i < 45; i++) inv.setItem(i, createItem(Material.GRAY_STAINED_GLASS_PANE, " "));
        refreshPartialTransactionMenu(player, inv);
        menuType.put(player.getUniqueId(), "PARTIAL");
        player.openInventory(inv);
    }

    private void refreshPartialTransactionMenu(Player player, Inventory inv) {
        PurchaseSession s = purchaseSessions.get(player.getUniqueId());
        Order o = activeOrders.get(s.orderId);
        if (o == null) { player.closeInventory(); return; }
        inv.setItem(13, createItem(o.type == OrderType.SELL ? Material.GOLD_INGOT : Material.GOLD_NUGGET, "§6§lДетали сделки", "§7Кол-во: §a" + formatNumber(s.amount), "§7Стоимость: §b" + formatNumber(s.amount * o.rate), "", "§eКликните по панелям для изменения"));
        inv.setItem(19, createItem(Material.LIME_STAINED_GLASS_PANE, "§a§l+1"));
        inv.setItem(20, createItem(Material.LIME_STAINED_GLASS_PANE, "§a§l+5"));
        inv.setItem(21, createItem(Material.LIME_STAINED_GLASS_PANE, "§a§l+10"));
        inv.setItem(22, createItem(Material.LIME_STAINED_GLASS_PANE, "§a§l+100"));
        inv.setItem(28, createItem(Material.RED_STAINED_GLASS_PANE, "§c§l-1"));
        inv.setItem(29, createItem(Material.RED_STAINED_GLASS_PANE, "§c§l-5"));
        inv.setItem(30, createItem(Material.RED_STAINED_GLASS_PANE, "§c§l-10"));
        inv.setItem(31, createItem(Material.RED_STAINED_GLASS_PANE, "§c§l-100"));
        inv.setItem(24, createItem(Material.EMERALD_BLOCK, "§a§lПОДТВЕРДИТЬ"));
        inv.setItem(25, createItem(Material.BARRIER, "§c§lОТМЕНА"));
    }

    private void handlePartialTransactionClick(Player player, ItemStack item) {
        PurchaseSession s = purchaseSessions.get(player.getUniqueId());
        Order o = activeOrders.get(s.orderId);
        if (o == null) { player.closeInventory(); return; }
        String n = ChatColor.stripColor(item.getItemMeta().getDisplayName());
        if (n.startsWith("+")) {
            s.amount = Math.min(o.amount, s.amount + Double.parseDouble(n.substring(1)));
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1.2f);
        } else if (n.startsWith("-")) {
            s.amount = Math.max(1, s.amount - Double.parseDouble(n.substring(1)));
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 0.8f);
        } else if (item.getType() == Material.BARRIER) {
            openMainMenu(player);
        } else if (item.getType() == Material.EMERALD_BLOCK) {
            double cost = s.amount * o.rate;
            if (o.type == OrderType.SELL) {
                if (economy.has(player, cost)) {
                    economy.withdrawPlayer(player, cost);
                    givePraims(player, s.amount);
                    economy.depositPlayer(Bukkit.getOfflinePlayer(o.owner), cost);
                    player.sendMessage("§a✓ Куплено §e" + formatNumber(s.amount) + " §aпраймов!");
                } else { player.sendMessage("§cНедостаточно средств!"); return; }
            } else {
                if (takePraims(player, s.amount)) {
                    economy.depositPlayer(player, cost);
                    givePraimsToOffline(Bukkit.getOfflinePlayer(o.owner), s.amount);
                    player.sendMessage("§a✓ Продано §e" + formatNumber(s.amount) + " §aпраймов!");
                } else { player.sendMessage("§cНедостаточно праймов!"); return; }
            }
            o.amount -= s.amount;
            if (o.amount < 0.01) activeOrders.remove(s.orderId);
            saveOrders();
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            openMainMenu(player);
        }
        refreshPartialTransactionMenu(player, player.getOpenInventory().getTopInventory());
    }

    private void givePraimsToOffline(OfflinePlayer p, double amt) {
        getConfig().set("praims." + p.getUniqueId(), getConfig().getDouble("praims." + p.getUniqueId(), 0.0) + amt);
        saveConfig();
    }

    private void handleMyOrdersClick(Player player, ItemStack item) {
        if (item.getType() == Material.ARROW) openMainMenu(player);
        else if (item.hasItemMeta() && item.getItemMeta().getLore() != null) {
            UUID id = activeOrders.entrySet().stream().filter(e -> e.getValue().owner.equals(player.getUniqueId())).map(Map.Entry::getKey).findFirst().orElse(null);
            if (id != null) {
                Order o = activeOrders.remove(id);
                if (o.type == OrderType.SELL) givePraims(player, o.amount);
                else economy.depositPlayer(player, o.amount * o.rate);
                saveOrders();
                player.sendMessage("§a✓ Заявка отменена!");
                openMainMenu(player);
            }
        }
    }

    @EventHandler public void onInventoryClose(InventoryCloseEvent e) { menuType.remove(e.getPlayer().getUniqueId()); }

    private ItemStack createBuyAmountItem(double p, double r, double b) {
        boolean can = b >= p * r;
        return createItem(can ? Material.PAPER : Material.BARRIER, (can ? "§e" : "§c") + formatNumber(p), "§7Стоимость: §b" + formatNumber(p * r), "", (can ? "§aКлик для создания" : "§cНедостаточно средств"));
    }

    private ItemStack createSellAmountItem(double p, double r, double b) {
        boolean can = b >= p;
        return createItem(can ? Material.WRITABLE_BOOK : Material.BARRIER, (can ? "§e" : "§c") + formatNumber(p), "§7Получите: §b" + formatNumber(p * r), "", (can ? "§aКлик для создания" : "§cНедостаточно праймов"));
    }

    private ItemStack createItem(Material m, String n, String... l) {
        ItemStack i = new ItemStack(m);
        ItemMeta mt = i.getItemMeta();
        mt.setDisplayName(n);
        if (l.length > 0) mt.setLore(Arrays.asList(l));
        i.setItemMeta(mt);
        return i;
    }

    public double getPraims(Player p) { return getConfig().getDouble("praims." + p.getUniqueId(), 0.0); }
    public boolean takePraims(Player p, double a) {
        double c = getPraims(p);
        if (c < a) return false;
        getConfig().set("praims." + p.getUniqueId(), c - a);
        saveConfig();
        return true;
    }
    public boolean givePraims(Player p, double a) {
        getConfig().set("praims." + p.getUniqueId(), getPraims(p) + a);
        saveConfig();
        return true;
    }

    private String formatNumber(double n) {
        if (n >= 1e9) return String.format("%.1fB", n / 1e9);
        if (n >= 1e6) return String.format("%.1fM", n / 1e6);
        if (n >= 1e3) return String.format("%.1fK", n / 1e3);
        return String.format("%.0f", n);
    }

    private double parseFormattedNumber(String s) {
        s = s.toUpperCase().trim();
        double m = 1;
        if (s.endsWith("B")) { m = 1e9; s = s.substring(0, s.length() - 1); }
        else if (s.endsWith("M")) { m = 1e6; s = s.substring(0, s.length() - 1); }
        else if (s.endsWith("K")) { m = 1e3; s = s.substring(0, s.length() - 1); }
        return Double.parseDouble(s) * m;
    }

    private enum OrderType { SELL, BUY }
    private static class Order {
        UUID owner; OrderType type; double amount; double rate; long timestamp;
        Order(UUID o, OrderType t, double a, double r, long ts) {
            this.owner = o; this.type = t; this.amount = a; this.rate = r; this.timestamp = ts;
        }
    }

    private double calculateRate() {
        int s = (int)activeOrders.values().stream().filter(o -> o.type == OrderType.SELL).count();
        int b = (int)activeOrders.values().stream().filter(o -> o.type == OrderType.BUY).count();
        double base = getConfig().getDouble("base-rate", 400000.0);
        double vol = getConfig().getDouble("volatility", 0.05);
        return Math.max(base + (b - s) * vol * base, getConfig().getDouble("min-rate", 100000.0));
    }
    
    private int getPlayerOrdersCount(Player p) {
        return (int)activeOrders.values().stream().filter(o -> o.owner.equals(p.getUniqueId())).count();
    }
}
