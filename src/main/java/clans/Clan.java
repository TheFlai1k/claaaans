package clans;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class Clan {
    static final String[][] BRACKETS = {{"[", "]"}, {"«", "»"}, {"⚔ ", " |"}, {"<", ">"}, {"✦ ", " ✦"}};

    String tag, color = "#FFAA00", color2 = "#FF5555";
    boolean gradient, bold, italic, underline, friendlyFire;
    int bracket, kills;
    UUID leader, founder;
    final Set<UUID> members = new LinkedHashSet<>();
    final Set<UUID> officers = new HashSet<>();
    ItemStack emblem;

    Clan(String tag) { this.tag = tag; }

    String id() { return tag.toLowerCase(Locale.ROOT); }

    Component prefix() {
        // "<" экранируется, чтобы MiniMessage не принял скобку за тег
        String text = (BRACKETS[bracket][0] + tag + BRACKETS[bracket][1]).replace("<", "\\<");
        if (bold) text = "<bold>" + text + "</bold>";
        if (italic) text = "<italic>" + text + "</italic>";
        if (underline) text = "<underlined>" + text + "</underlined>";
        text = gradient
                ? "<gradient:" + color + ":" + color2 + ">" + text + "</gradient>"
                : "<color:" + color + ">" + text + "</color>";
        return MiniMessage.miniMessage().deserialize(text);
    }

    void broadcast(Component message) {
        for (UUID id : members) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.sendMessage(message);
        }
    }
}
