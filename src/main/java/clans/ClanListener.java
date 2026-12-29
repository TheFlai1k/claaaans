package clans;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;

public class ClanListener implements Listener {
    private final ClanPlugin plugin;

    ClanListener(ClanPlugin plugin) { this.plugin = plugin; }

    @EventHandler(ignoreCancelled = true)
    public void chat(AsyncChatEvent e) {
        ChatRenderer old = e.renderer();
        e.renderer((source, name, message, viewer) -> {
            Component line = old.render(source, name, message, viewer);
            return plugin.prefix(source.getUniqueId()).append(line);
        });
    }

    @EventHandler
    public void join(PlayerJoinEvent e) {
        plugin.refresh(e.getPlayer());
        notifyClan(e.getPlayer(), " зашёл на сервер.");
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        notifyClan(e.getPlayer(), " вышел с сервера.");
    }

    private void notifyClan(Player p, String what) {
        Clan c = plugin.clanOf(p.getUniqueId());
        if (c != null) c.broadcast(Component.text(p.getName() + what, NamedTextColor.GRAY));
    }

    @EventHandler(ignoreCancelled = true)
    public void damage(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;
        if (!(e.getDamageSource().getCausingEntity() instanceof Player attacker) || attacker.equals(victim)) return;
        Clan c = plugin.clanOf(victim.getUniqueId());
        if (c != null && !c.friendlyFire && c.members.contains(attacker.getUniqueId())) e.setCancelled(true);
    }

    @EventHandler
    public void death(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        notifyClan(victim, " погиб.");
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) return;
        Clan c = plugin.clanOf(killer.getUniqueId());
        if (c == null || c.members.contains(victim.getUniqueId())) return;

        if (plugin.getConfig().getBoolean("block-same-ip") && killer.getAddress() != null && victim.getAddress() != null
                && killer.getAddress().getAddress().equals(victim.getAddress().getAddress())) return;

        // защита от накрутки: ключ по клану, чтобы соклановцы не убивали одну жертву по очереди
        String key = c.id() + ":" + victim.getUniqueId();
        long now = System.currentTimeMillis();
        long cooldown = plugin.getConfig().getLong("kill-cooldown-hours") * 3_600_000;
        if (now - plugin.killTimes.getOrDefault(key, 0L) < cooldown) return;
        plugin.killTimes.put(key, now);
        c.kills++;
        plugin.save();
    }

    @EventHandler
    public void click(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        e.setCancelled(true);
        if (!menu.settings || e.getClickedInventory() != menu.getInventory()) return;
        Player p = (Player) e.getWhoClicked();
        Clan c = plugin.clanOf(p.getUniqueId());
        if (c == null || !c.leader.equals(p.getUniqueId())) return;

        int slot = e.getSlot();
        if (slot < 16) {
            if (e.isRightClick()) c.color2 = Menu.COLORS[slot];
            else c.color = Menu.COLORS[slot];
        } else if (slot == 27) c.bold = !c.bold;
        else if (slot == 28) c.italic = !c.italic;
        else if (slot == 29) c.underline = !c.underline;
        else if (slot == 30) c.bracket = (c.bracket + 1) % Clan.BRACKETS.length;
        else if (slot == 31) c.gradient = !c.gradient;
        else if (slot == 32) c.friendlyFire = !c.friendlyFire;
        else return;

        plugin.save();
        plugin.refreshAll();
        menu.draw(c);
    }

    @EventHandler
    public void drag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }
}
