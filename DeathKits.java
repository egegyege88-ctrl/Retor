package me.deathkits;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class DeathKits extends JavaPlugin implements Listener {
    private NamespacedKey idKey;
    private File dataFile;
    private YamlConfiguration data;

    static class Menu implements InventoryHolder {
        Inventory inv;
        public Inventory getInventory() { return inv; }
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        idKey = new NamespacedKey(this, "id");
        dataFile = new File(getDataFolder(), "data.yml");
        data = YamlConfiguration.loadConfiguration(dataFile);
        getServer().getPluginManager().registerEvents(this, this);
        // Сферы действуют, пока лежат во второй руке
        Bukkit.getScheduler().runTaskTimer(this, this::applySpheres, 20L, 20L);
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (!(s instanceof Player)) return true;
        Menu m = new Menu();
        m.inv = Bukkit.createInventory(m, 27, "§4§lМеню китов");
        m.inv.setItem(11, item(Material.IRON_SWORD, "§aPVP кит", null,
                "§7Бесплатно раз в " + getConfig().getInt("free-cooldown-minutes") + " мин"));
        m.inv.setItem(15, item(Material.NETHERITE_SWORD, "§4§lСмертельный кит", null,
                "§7Цена: §e" + getConfig().getInt("death-price") + " PlayerPoints",
                "§cShift + клик для покупки"));
        m.inv.setItem(12, paid(Material.BOW, "§eКит Лучника", "archer-price"));
        m.inv.setItem(13, paid(Material.DIAMOND_CHESTPLATE, "§9Кит Танка", "tank-price"));
        m.inv.setItem(14, paid(Material.ENDER_PEARL, "§8Кит Ниндзя", "ninja-price"));
        ((Player) s).openInventory(m.inv);
        return true;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Menu)) return;
        e.setCancelled(true);
        HumanEntity h = e.getWhoClicked();
        if (!(h instanceof Player)) return;
        Player p = (Player) h;
        if (e.getRawSlot() == 11) freeKit(p);
        else if (e.getRawSlot() == 15 && e.isShiftClick()) deathKit(p);
        else if (e.getRawSlot() >= 12 && e.getRawSlot() <= 14 && e.isShiftClick()) extraKit(p, e.getRawSlot());
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    private void freeKit(Player p) {
        String path = "cooldown." + p.getUniqueId();
        long left = data.getLong(path) - System.currentTimeMillis();
        if (left > 0) {
            p.sendMessage("§cПодожди ещё " + (left / 60000) + " мин " + (left / 1000 % 60) + " сек");
            return;
        }
        data.set(path, System.currentTimeMillis() + getConfig().getInt("free-cooldown-minutes") * 60000L);
        try { data.save(dataFile); } catch (IOException ex) { getLogger().warning(ex.getMessage()); }

        give(p,
            ench(item(Material.DIAMOND_SWORD, "§aМеч бойца", null), "sharpness", 3),
            ench(item(Material.DIAMOND_HELMET, "§aШлем бойца", null), "protection", 2),
            ench(item(Material.DIAMOND_CHESTPLATE, "§aНагрудник бойца", null), "protection", 2),
            ench(item(Material.DIAMOND_LEGGINGS, "§aПоножи бойца", null), "protection", 2),
            ench(item(Material.DIAMOND_BOOTS, "§aБотинки бойца", null), "protection", 2),
            new ItemStack(Material.GOLDEN_APPLE, 8),
            new ItemStack(Material.COOKED_BEEF, 32));
        p.closeInventory();
        p.sendMessage("§aТы получил PVP кит!");
    }

    private void deathKit(Player p) {
        if (!takePoints(p, getConfig().getInt("death-price"))) {
            p.sendMessage("§cНе хватает PlayerPoints или плагин не установлен.");
            return;
        }
        ItemStack[] armor = {
            item(Material.NETHERITE_HELMET, "§4Шлем Смерти", null),
            item(Material.NETHERITE_CHESTPLATE, "§4Нагрудник Смерти", null),
            item(Material.NETHERITE_LEGGINGS, "§4Поножи Смерти", null),
            item(Material.NETHERITE_BOOTS, "§4Ботинки Смерти", null)
        };
        for (ItemStack i : armor) {
            ench(ench(ench(i, "protection", 5), "unbreaking", 5), "mending", 1);
            give(p, i);
        }
        ItemStack sword = item(Material.NETHERITE_SWORD, "§4§lКоса Смерти", null);
        ench(ench(ench(sword, "sharpness", 7), "fire_aspect", 2), "unbreaking", 5);

        give(p, sword,
            potion("§6§lЗелье Победителя", Color.ORANGE, "INCREASE_DAMAGE", "SPEED", "REGENERATION"),
            potion("§6§lЗелье Победителя", Color.ORANGE, "INCREASE_DAMAGE", "SPEED", "REGENERATION"),
            potion("§5Зелье Титана", Color.PURPLE, "DAMAGE_RESISTANCE", "FIRE_RESISTANCE", "ABSORPTION"),
            ench(item(Material.TOTEM_OF_UNDYING, "§5§lТалисман Бездны", "abyss",
                    "§7При спасении: сила и сопротивление"), "unbreaking", 1),
            ench(item(Material.TOTEM_OF_UNDYING, "§b§lТалисман Ветра", "wind",
                    "§7При спасении: скорость и прыгучесть"), "unbreaking", 1),
            item(Material.PLAYER_HEAD, "§cСфера Ярости", "rage", "§7Во второй руке: сила"),
            item(Material.PLAYER_HEAD, "§aСфера Жизни", "life", "§7Во второй руке: регенерация"),
            new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 8),
            new ItemStack(Material.ENDER_PEARL, 16));
        p.closeInventory();
        p.sendMessage("§4Ты купил Смертельный кит!");
    }

    private ItemStack paid(Material mat, String name, String key) {
        return item(mat, name, null, "§7Цена: §e" + getConfig().getInt(key) + " PlayerPoints",
                "§cShift + клик для покупки");
    }

    private void extraKit(Player p, int slot) {
        String key = slot == 12 ? "archer-price" : slot == 13 ? "tank-price" : "ninja-price";
        if (!takePoints(p, getConfig().getInt(key))) {
            p.sendMessage("§cНе хватает PlayerPoints или плагин не установлен.");
            return;
        }
        if (slot == 12) {
            give(p,
                ench(ench(item(Material.BOW, "§eЛук Охотника", null), "power", 4), "infinity", 1),
                new ItemStack(Material.ARROW, 1),
                ench(item(Material.IRON_CHESTPLATE, "§eКуртка Лучника", null), "projectile_protection", 4),
                potion("§eЗелье Охотника", Color.YELLOW, "SPEED"),
                new ItemStack(Material.GOLDEN_APPLE, 8));
        } else if (slot == 13) {
            give(p,
                ench(item(Material.DIAMOND_HELMET, "§9Шлем Танка", null), "protection", 4),
                ench(item(Material.DIAMOND_CHESTPLATE, "§9Нагрудник Танка", null), "protection", 4),
                ench(item(Material.DIAMOND_LEGGINGS, "§9Поножи Танка", null), "protection", 4),
                ench(item(Material.DIAMOND_BOOTS, "§9Ботинки Танка", null), "protection", 4),
                item(Material.SHIELD, "§9Щит Танка", null),
                potion("§9Зелье Стены", Color.BLUE, "DAMAGE_RESISTANCE"),
                new ItemStack(Material.GOLDEN_APPLE, 16));
        } else {
            give(p,
                ench(item(Material.IRON_SWORD, "§8Клинок Ниндзя", null), "sharpness", 5),
                ench(item(Material.LEATHER_BOOTS, "§8Тихие ботинки", null), "feather_falling", 4),
                potion("§8Зелье Тени", Color.BLACK, "INVISIBILITY", "SPEED"),
                new ItemStack(Material.ENDER_PEARL, 16));
        }
        p.closeInventory();
        p.sendMessage("§aКит куплен!");
    }

    private boolean takePoints(Player p, int amount) {
        Plugin pp = Bukkit.getPluginManager().getPlugin("PlayerPoints");
        if (pp == null || !pp.isEnabled()) return false;
        try {
            Object api = pp.getClass().getMethod("getAPI").invoke(pp);
            return (boolean) api.getClass().getMethod("take", UUID.class, int.class)
                    .invoke(api, p.getUniqueId(), amount);
        } catch (ReflectiveOperationException ex) {
            getLogger().warning("PlayerPoints: " + ex);
            return false;
        }
    }

    private ItemStack item(Material mat, String name, String id, String... lore) {
        ItemStack i = new ItemStack(mat);
        ItemMeta m = i.getItemMeta();
        m.setDisplayName(name);
        m.setLore(Arrays.asList(lore));
        if (id != null) m.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, id);
        i.setItemMeta(m);
        return i;
    }

    private ItemStack ench(ItemStack i, String key, int level) {
        Enchantment e = Enchantment.getByKey(NamespacedKey.minecraft(key));
        if (e != null) i.addUnsafeEnchantment(e, level);
        return i;
    }

    private ItemStack potion(String name, Color color, String... effects) {
        ItemStack i = item(Material.POTION, name, null);
        PotionMeta m = (PotionMeta) i.getItemMeta();
        m.setColor(color);
        for (String ef : effects) {
            PotionEffectType t = PotionEffectType.getByName(ef);
            if (t != null) m.addCustomEffect(new PotionEffect(t, 20 * 180, 1), true);
        }
        i.setItemMeta(m);
        return i;
    }

    private void give(Player p, ItemStack... items) {
        for (ItemStack left : p.getInventory().addItem(items).values())
            p.getWorld().dropItemNaturally(p.getLocation(), left);
    }

    private String id(ItemStack i) {
        if (i == null || !i.hasItemMeta()) return null;
        return i.getItemMeta().getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
    }

    private void effect(Player p, String name, int ticks, int amp) {
        PotionEffectType t = PotionEffectType.getByName(name);
        if (t != null) p.addPotionEffect(new PotionEffect(t, ticks, amp));
    }

    private void applySpheres() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            String id = id(p.getInventory().getItemInOffHand());
            if ("rage".equals(id)) effect(p, "INCREASE_DAMAGE", 60, 0);
            if ("life".equals(id)) effect(p, "REGENERATION", 60, 0);
        }
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        if (id(e.getItemInHand()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTotem(EntityResurrectEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        Player p = (Player) e.getEntity();
        ItemStack used = p.getInventory().getItemInMainHand();
        if (used.getType() != Material.TOTEM_OF_UNDYING)
            used = p.getInventory().getItemInOffHand();
        String id = id(used);
        if (id == null) return;
        // На следующий тик, чтобы ванильный тотем не перебил эффекты
        Bukkit.getScheduler().runTask(this, () -> {
            if (id.equals("abyss")) {
                effect(p, "INCREASE_DAMAGE", 300, 1);
                effect(p, "DAMAGE_RESISTANCE", 300, 1);
            } else if (id.equals("wind")) {
                effect(p, "SPEED", 400, 2);
                effect(p, "JUMP", 400, 1);
            }
        });
    }
}
