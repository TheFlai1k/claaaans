package clans;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;

public class Menu implements InventoryHolder {
    // 16 цветов чата и шерсть для них, в одном порядке
    static final String[] COLORS = {"#FFFFFF", "#AAAAAA", "#555555", "#000000", "#FF5555", "#AA0000", "#FFAA00", "#FFFF55",
            "#55FF55", "#00AA00", "#55FFFF", "#00AAAA", "#5555FF", "#0000AA", "#FF55FF", "#AA00AA"};
    private static final String[] WOOL = {"WHITE", "LIGHT_GRAY", "GRAY", "BLACK", "PINK", "RED", "ORANGE", "YELLOW",
            "LIME", "GREEN", "LIGHT_BLUE", "CYAN", "BLUE", "BROWN", "MAGENTA", "PURPLE"};

    final boolean settings;
    private Inventory inventory;

    private Menu(boolean settings) { this.settings = settings; }

    @Override
    public Inventory getInventory() { return inventory; }

    static void openSettings(Player p, Clan clan) {
        Menu menu = new Menu(true);
        menu.inventory = Bukkit.createInventory(menu, 36, Component.text("Настройка тега"));
        menu.draw(clan);
        p.openInventory(menu.inventory);
    }

    void draw(Clan c) {
        for (int i = 0; i < 16; i++)
            inventory.setItem(i, item(new ItemStack(Material.valueOf(WOOL[i] + "_WOOL")),
                    Component.text("ЛКМ: основной цвет, ПКМ: второй", net.kyori.adventure.text.format.TextColor.fromHexString(COLORS[i])),
                    List.of()));
        button(27, Material.ANVIL, "Жирный", c.bold);
        button(28, Material.FEATHER, "Курсив", c.italic);
        button(29, Material.STRING, "Подчёркнутый", c.underline);
        button(30, Material.NAME_TAG, "Сменить скобки", null);
        button(31, Material.PRISMARINE_CRYSTALS, "Градиент", c.gradient);
        button(32, Material.IRON_SWORD, "Урон по своим", c.friendlyFire);
        inventory.setItem(35, item(new ItemStack(Material.PAPER), c.prefix(), List.of(plain("Так выглядит тег"))));
    }

    private void button(int slot, Material m, String name, Boolean on) {
        String state = on == null ? "" : on ? ": вкл" : ": выкл";
        inventory.setItem(slot, item(new ItemStack(m), plain(name + state), List.of()));
    }

    static void openTop(ClanPlugin plugin, Player p) {
        Menu menu = new Menu(false);
        menu.inventory = Bukkit.createInventory(menu, 27, Component.text("Топ кланов по убийствам"));
        List<Clan> top = plugin.clans.values().stream()
                .sorted(Comparator.comparingInt((Clan c) -> c.kills).reversed()).limit(27).toList();
        for (int i = 0; i < top.size(); i++) {
            Clan c = top.get(i);
            ItemStack icon = c.emblem != null ? c.emblem.clone() : new ItemStack(Material.WHITE_BANNER);
            menu.inventory.setItem(i, item(icon, plain((i + 1) + ". ").append(c.prefix()),
                    List.of(plain("Убийств: " + c.kills), plain("Участников: " + c.members.size()))));
        }
        p.openInventory(menu.inventory);
    }

    private static Component plain(String text) {
        return Component.text(text).decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack item(ItemStack stack, Component name, List<Component> lore) {
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(name);
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }
}
