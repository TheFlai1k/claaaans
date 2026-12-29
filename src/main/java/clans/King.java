package clans;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.EquippableComponent;
import org.bukkit.persistence.PersistentDataType;

class King implements Listener {
    private final ClanPlugin plugin;
    private final NamespacedKey hearts, crownKey;
    UUID uuid;
    /** Номер действующей короны: старые копии перестают делать королём. */
    private int serial;
    /** Тег клана (в нижнем регистре) -> присягнул или мятежник. */
    final Map<String, Boolean> oaths = new HashMap<>();
    String war = "";

    King(ClanPlugin plugin) {
        this.plugin = plugin;
        hearts = new NamespacedKey(plugin, "king_hearts");
        crownKey = new NamespacedKey(plugin, "crown");
        YamlConfiguration y = YamlConfiguration.loadConfiguration(new java.io.File(plugin.getDataFolder(), "data.yml"));
        String id = y.getString("king");
        if (id != null) uuid = UUID.fromString(id);
        serial = y.getInt("crown-serial");
        war = y.getString("war", "");
        var section = y.getConfigurationSection("oaths");
        if (section != null) section.getKeys(false).forEach(k -> oaths.put(k, section.getBoolean(k)));
    }

    void save(YamlConfiguration y) {
        y.set("king", uuid == null ? null : uuid.toString());
        y.set("crown-serial", serial);
        y.set("war", war);
        oaths.forEach((k, v) -> y.set("oaths." + k, v));
    }

    void give(Player p) {
        serial++;
        ItemStack crown = new ItemStack(Material.DIAMOND_HELMET);
        ItemMeta meta = crown.getItemMeta();
        meta.displayName(Component.text("Королевская корона", NamedTextColor.GOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.addEnchant(Enchantment.PROTECTION, 4, true);
        meta.setItemModel(new NamespacedKey("clans", "crown"));
        // без своей модели брони на голове рисуется 3D-модель предмета
        EquippableComponent equip = meta.getEquippable();
        equip.setSlot(EquipmentSlot.HEAD);
        equip.setModel(null);
        meta.setEquippable(equip);
        meta.getPersistentDataContainer().set(crownKey, PersistentDataType.INTEGER, serial);
        crown.setItemMeta(meta);
        p.getInventory().addItem(crown).values().forEach(rest -> p.getWorld().dropItem(p.getLocation(), rest));
        plugin.save();
    }

    private boolean isCrown(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        Integer n = item.getItemMeta().getPersistentDataContainer().get(crownKey, PersistentDataType.INTEGER);
        return n != null && n == serial;
    }

    @EventHandler
    public void drop(ItemSpawnEvent e) {
        if (isCrown(e.getEntity().getItemStack())) {
            e.getEntity().setUnlimitedLifetime(true);
            e.getEntity().setGlowing(true);
        }
    }

    /** Раз в полсекунды смотрим, на ком корона. */
    void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            Player wearer = Bukkit.getOnlinePlayers().stream()
                    .filter(p -> !p.isDead() && isCrown(p.getInventory().getHelmet()))
                    .findFirst().orElse(null);
            UUID now = wearer != null ? wearer.getUniqueId() : null;
            // офлайн-король остаётся королём
            if (now == null && uuid != null && Bukkit.getPlayer(uuid) == null) return;
            if (Objects.equals(now, uuid)) return;
            uuid = now;
            oaths.clear();
            plugin.save();
            plugin.refreshAll();
            if (wearer == null) {
                Bukkit.broadcast(Component.text("♛ Корона потеряна. Трон пуст!", NamedTextColor.RED));
                return;
            }
            Title title = Title.title(Component.text("♛ НОВЫЙ КОРОЛЬ ♛", NamedTextColor.GOLD),
                    Component.text(wearer.getName(), NamedTextColor.YELLOW));
            for (Player other : Bukkit.getOnlinePlayers()) {
                other.showTitle(title);
                other.playSound(other.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            }
        }, 10, 10);
    }

    /** +5 сердец королю, остальным убрать. */
    void applyHearts(Player p) {
        AttributeInstance health = p.getAttribute(Attribute.MAX_HEALTH);
        boolean isKing = p.getUniqueId().equals(uuid);
        boolean has = health.getModifier(hearts) != null;
        if (isKing && !has) health.addModifier(new AttributeModifier(hearts, 10, AttributeModifier.Operation.ADD_NUMBER));
        if (!isKing && has) health.removeModifier(hearts);
    }

    void decree(String text) {
        Bukkit.broadcast(Component.text("♛ Указ короля: " + text, NamedTextColor.GOLD));
    }
}
