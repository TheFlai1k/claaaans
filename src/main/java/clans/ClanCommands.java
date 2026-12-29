package clans;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Tag;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class ClanCommands implements TabExecutor {
    private record Invite(String clan, long until) {}

    private final ClanPlugin plugin;
    private final Map<UUID, Invite> invites = new HashMap<>();

    ClanCommands(ClanPlugin plugin) { this.plugin = plugin; }

    static void say(CommandSender to, String text) {
        to.sendMessage(Component.text(text, NamedTextColor.YELLOW));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) return true;
        UUID me = p.getUniqueId();
        Clan clan = plugin.clanOf(me);

        if (command.getName().equals("c")) {
            if (clan == null) say(p, "Ты не в клане.");
            else if (args.length == 0) say(p, "/c <сообщение>");
            else clan.broadcast(Component.text("[Клан] ", NamedTextColor.GREEN)
                    .append(Component.text(p.getName() + ": " + String.join(" ", args), NamedTextColor.WHITE)));
            return true;
        }

        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        String arg = args.length > 1 ? args[1] : "";

        switch (sub) {
            case "create" -> {
                if (clan != null) say(p, "Ты уже в клане.");
                else if (!arg.matches("[A-Za-zА-Яа-яЁё0-9]{2,6}")) say(p, "Тег: 2–6 букв или цифр.");
                else if (plugin.clans.containsKey(arg.toLowerCase(Locale.ROOT))) say(p, "Такой клан уже есть.");
                else {
                    Clan c = new Clan(arg);
                    c.leader = me;
                    c.founder = me;
                    c.members.add(me);
                    plugin.clans.put(c.id(), c);
                    changed();
                    say(p, "Клан создан! Настройка: /clan menu");
                }
            }
            case "accept" -> {
                Invite invite = invites.remove(me);
                Clan c = invite == null ? null : plugin.clans.get(invite.clan());
                if (clan != null) say(p, "Ты уже в клане.");
                else if (c == null || invite.until() < System.currentTimeMillis()) say(p, "Нет активного приглашения.");
                else if (c.members.size() >= plugin.getConfig().getInt("max-members")) say(p, "В клане нет мест.");
                else {
                    c.members.add(me);
                    changed();
                    c.broadcast(Component.text(p.getName() + " вступил в клан!", NamedTextColor.GREEN));
                }
            }
            case "crown" -> {
                Player target = arg.isEmpty() ? p : Bukkit.getPlayerExact(arg);
                if (!p.isOp()) say(p, "Корону выдаёт только админ.");
                else if (target == null) say(p, "Игрок не в сети.");
                else {
                    plugin.king.give(target);
                    say(p, "Корона выдана: " + target.getName());
                }
            }
            case "oath" -> {
                if (clan == null || !clan.leader.equals(me)) say(p, "Присягает лидер клана.");
                else if (plugin.king.uuid == null || clan.members.contains(plugin.king.uuid)) say(p, "Присягать некому.");
                else if (!arg.equals("yes") && !arg.equals("no")) say(p, "/clan oath yes (присяга) или no (мятеж)");
                else {
                    boolean yes = arg.equals("yes");
                    plugin.king.oaths.put(clan.id(), yes);
                    changed();
                    Bukkit.broadcast(Component.text("Клан " + clan.tag
                            + (yes ? " присягнул королю!" : " поднял мятеж!"), NamedTextColor.GOLD));
                }
            }
            case "war" -> {
                Clan enemy = plugin.clans.get(arg.toLowerCase(Locale.ROOT));
                if (arg.equals("info")) say(p, plugin.king.war.isEmpty() ? "Войн не объявлено." : plugin.king.war);
                else if (clan == null || !clan.leader.equals(me)) say(p, "Войну объявляет лидер клана.");
                else if (enemy == null || enemy == clan) say(p, "/clan war <тег соперника> | info");
                else {
                    plugin.king.war = "Война: " + clan.tag + " против " + enemy.tag + ". Время назначит администрация.";
                    plugin.save();
                    Component news = Component.text(plugin.king.war, NamedTextColor.RED);
                    enemy.broadcast(news);
                    clan.broadcast(news);
                    Bukkit.getOnlinePlayers().stream().filter(Player::isOp).forEach(op -> op.sendMessage(news));
                }
            }
            case "wartime" -> {
                if (!p.isOp()) say(p, "Только админ.");
                else {
                    plugin.king.war = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                    plugin.save();
                    Bukkit.broadcast(Component.text("⚔ " + plugin.king.war, NamedTextColor.RED));
                }
            }
            case "decree" -> {
                if (!me.equals(plugin.king.uuid)) say(p, "Указы издаёт только король.");
                else if (args.length < 2) say(p, "/clan decree <текст>");
                else plugin.king.decree(String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
            }
            case "top" -> Menu.openTop(plugin, p);
            case "invite", "kick", "promote", "demote", "leader", "leave", "disband", "menu", "emblem", "info" -> {
                if (clan == null) say(p, "Ты не в клане.");
                else member(p, clan, sub, arg);
            }
            default -> say(p, "/clan create <тег> | invite <ник> | accept | leave | kick <ник> | promote <ник> | "
                    + "demote <ник> | leader <ник> | disband | menu | emblem | info | top;  чат: /c <текст>");
        }
        return true;
    }

    private void member(Player p, Clan clan, String sub, String arg) {
        UUID me = p.getUniqueId();
        boolean leader = clan.leader.equals(me);
        boolean officer = leader || clan.officers.contains(me);
        // ищем среди участников, в том числе офлайн
        UUID target = clan.members.stream()
                .filter(id -> arg.equalsIgnoreCase(Bukkit.getOfflinePlayer(id).getName()))
                .findFirst().orElse(null);

        switch (sub) {
            case "info" -> {
                say(p, "Клан " + clan.tag + ", убийств: " + clan.kills);
                for (UUID id : clan.members) {
                    String role = id.equals(clan.leader) ? " (лидер)" : clan.officers.contains(id) ? " (офицер)" : "";
                    say(p, " • " + Bukkit.getOfflinePlayer(id).getName() + role
                            + (Bukkit.getPlayer(id) != null ? " — онлайн" : ""));
                }
            }
            case "leave" -> {
                if (leader) say(p, "Сначала передай лидерство (/clan leader <ник>) или распусти клан.");
                else {
                    remove(clan, me);
                    say(p, "Ты вышел из клана.");
                    clan.broadcast(Component.text(p.getName() + " покинул клан.", NamedTextColor.RED));
                }
            }
            case "invite" -> {
                Player other = Bukkit.getPlayerExact(arg);
                if (!officer) say(p, "Приглашать могут лидер и офицеры.");
                else if (other == null || plugin.clanOf(other.getUniqueId()) != null) say(p, "Игрок офлайн или уже в клане.");
                else {
                    invites.put(other.getUniqueId(), new Invite(clan.id(), System.currentTimeMillis() + 60_000));
                    say(p, "Приглашение отправлено.");
                    say(other, "Тебя зовут в клан " + clan.tag + ". Напиши /clan accept (60 секунд).");
                }
            }
            case "kick" -> {
                if (!officer || target == null || target.equals(me) || target.equals(clan.leader)
                        || (!leader && clan.officers.contains(target))) say(p, "Нельзя выгнать этого игрока.");
                else {
                    remove(clan, target);
                    clan.broadcast(Component.text(arg + " выгнан из клана.", NamedTextColor.RED));
                }
            }
            case "emblem" -> {
                ItemStack item = p.getInventory().getItemInMainHand();
                if (!officer) say(p, "Герб меняют лидер и офицеры.");
                else if (!Tag.ITEMS_BANNERS.isTagged(item.getType())) say(p, "Возьми флаг в руку.");
                else {
                    clan.emblem = item.asOne();
                    plugin.save();
                    say(p, "Герб установлен. Флаг остался у тебя.");
                }
            }
            default -> {
                if (!leader) say(p, "Это может только лидер.");
                else if (sub.equals("menu")) Menu.openSettings(p, clan);
                else if (sub.equals("disband")) {
                    if (!arg.equals("confirm")) say(p, "Подтверди: /clan disband confirm");
                    else {
                        clan.broadcast(Component.text("Клан распущен.", NamedTextColor.RED));
                        plugin.clans.remove(clan.id());
                        changed();
                    }
                } else if (target == null || target.equals(me)) say(p, "Нет такого участника.");
                else {
                    if (sub.equals("promote")) clan.officers.add(target);
                    if (sub.equals("demote")) clan.officers.remove(target);
                    if (sub.equals("leader")) {
                        clan.officers.remove(target);
                        clan.officers.add(me);
                        clan.leader = target;
                    }
                    plugin.save();
                    say(p, "Готово.");
                }
            }
        }
    }

    private void remove(Clan clan, UUID id) {
        clan.members.remove(id);
        clan.officers.remove(id);
        changed();
    }

    private void changed() {
        plugin.save();
        plugin.refreshAll();
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command command, String alias, String[] args) {
        if (command.getName().equals("c")) return List.of();
        if (args.length != 1) return null; // null = подсказывать ники
        return java.util.stream.Stream.of("create", "invite", "accept", "leave", "kick", "promote", "demote",
                "leader", "disband", "menu", "emblem", "info", "top", "war", "wartime", "decree", "crown", "oath")
                .filter(x -> x.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
    }
}
