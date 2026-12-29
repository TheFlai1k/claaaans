package clans;

import java.io.File;
import java.io.IOException;
import java.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

public class ClanPlugin extends JavaPlugin {
    King king;
    final Map<String, Clan> clans = new java.util.concurrent.ConcurrentHashMap<>();
    final Map<String, Long> killTimes = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        load();
        king = new King(this);
        ClanCommands commands = new ClanCommands(this);
        getCommand("clan").setExecutor(commands);
        getCommand("c").setExecutor(commands);
        getServer().getPluginManager().registerEvents(new ClanListener(this), this);
        king.start();
        refreshAll();
    }

    /** Корона короля, звезда основателя и тег клана. */
    Component prefix(java.util.UUID id) {
        Component result = Component.empty();
        if (id.equals(king.uuid))
            result = result.append(Component.text("♛ КОРОЛЬ ", net.kyori.adventure.text.format.NamedTextColor.GOLD,
                    net.kyori.adventure.text.format.TextDecoration.BOLD));
        Clan c = clanOf(id);
        if (c == null) return result;
        if (id.equals(c.founder))
            result = result.append(Component.text("★ ", net.kyori.adventure.text.format.NamedTextColor.AQUA));
        result = result.append(c.prefix());
        Boolean oath = king.oaths.get(c.id());
        if (oath != null)
            result = result.append(Component.text(oath ? " ⚜" : " ☠", oath
                    ? net.kyori.adventure.text.format.NamedTextColor.GOLD
                    : net.kyori.adventure.text.format.NamedTextColor.DARK_RED));
        return result.append(Component.space());
    }

    @Override
    public void onDisable() {
        // меню без слушателя позволило бы забрать предметы
        for (Player p : Bukkit.getOnlinePlayers())
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) p.closeInventory();
        save();
    }

    Clan clanOf(UUID player) {
        for (Clan c : clans.values()) if (c.members.contains(player)) return c;
        return null;
    }

    /** Тег в табе и над головой. */
    void refresh(Player p) {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        String teamName = "cl_" + p.getName();
        Team team = board.getTeam(teamName);
        if (team != null) team.unregister();
        king.applyHearts(p);

        Component prefix = prefix(p.getUniqueId());
        if (prefix.equals(Component.empty())) {
            p.playerListName(null);
            return;
        }
        team = board.registerNewTeam(teamName);
        team.prefix(prefix);
        team.addEntry(p.getName());
        p.playerListName(prefix.append(Component.text(p.getName())));
    }

    void refreshAll() {
        Bukkit.getOnlinePlayers().forEach(this::refresh);
    }

    private void load() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "data.yml"));
        ConfigurationSection all = y.getConfigurationSection("clans");
        if (all != null) for (String key : all.getKeys(false)) {
            ConfigurationSection s = all.getConfigurationSection(key);
            Clan c = new Clan(s.getString("tag"));
            c.color = s.getString("color");
            c.color2 = s.getString("color2");
            c.gradient = s.getBoolean("gradient");
            c.bold = s.getBoolean("bold");
            c.italic = s.getBoolean("italic");
            c.underline = s.getBoolean("underline");
            c.friendlyFire = s.getBoolean("friendlyFire");
            c.bracket = s.getInt("bracket");
            c.kills = s.getInt("kills");
            c.leader = UUID.fromString(s.getString("leader"));
            s.getStringList("members").forEach(m -> c.members.add(UUID.fromString(m)));
            s.getStringList("officers").forEach(m -> c.officers.add(UUID.fromString(m)));
            c.emblem = s.getItemStack("emblem");
            c.founder = UUID.fromString(s.getString("founder", s.getString("leader")));
            clans.put(c.id(), c);
        }
        for (String line : y.getStringList("kill-times")) {
            String[] parts = line.split("=");
            killTimes.put(parts[0], Long.parseLong(parts[1]));
        }
    }

    void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Clan c : clans.values()) {
            ConfigurationSection s = y.createSection("clans." + c.id());
            s.set("tag", c.tag);
            s.set("color", c.color);
            s.set("color2", c.color2);
            s.set("gradient", c.gradient);
            s.set("bold", c.bold);
            s.set("italic", c.italic);
            s.set("underline", c.underline);
            s.set("friendlyFire", c.friendlyFire);
            s.set("bracket", c.bracket);
            s.set("kills", c.kills);
            s.set("leader", c.leader.toString());
            s.set("members", c.members.stream().map(UUID::toString).toList());
            s.set("officers", c.officers.stream().map(UUID::toString).toList());
            s.set("emblem", c.emblem);
            s.set("founder", c.founder.toString());
        }
        if (king != null) king.save(y);
        y.set("kill-times", killTimes.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).toList());
        try {
            y.save(new File(getDataFolder(), "data.yml"));
        } catch (IOException e) {
            getLogger().severe("Не удалось сохранить data.yml: " + e.getMessage());
        }
    }
}
