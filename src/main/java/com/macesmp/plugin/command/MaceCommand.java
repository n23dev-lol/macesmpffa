package com.macesmp.plugin.command;

import com.macesmp.plugin.AbilityType;
import com.macesmp.plugin.MaceSMPPlugin;
import com.macesmp.plugin.Txt;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MaceCommand implements CommandExecutor, TabCompleter {
    private static final List<String> ADMIN_SUBS = List.of("give", "remove", "status", "pack", "reload");

    private final MaceSMPPlugin plugin;

    public MaceCommand(MaceSMPPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean admin(CommandSender s) {
        if (s.hasPermission("macesmp.admin")) return true;
        s.sendMessage(Txt.c(plugin.getConfig().getString("messages.no-permission", "&cNo permission.")));
        return false;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "give" -> {
                if (!admin(sender)) return true;
                if (args.length < 3) {
                    plugin.msg(sender, "Usage: /macesmp give <player> <ability>");
                    return true;
                }
                Player t = Bukkit.getPlayerExact(args[1]);
                AbilityType type = AbilityType.parse(args[2]);
                if (t == null) { plugin.msg(sender, "&cPlayer not online."); return true; }
                if (type == null) { plugin.msg(sender, "&cUnknown ability. Use: " + abilityNames()); return true; }
                // one Mace per player: the old one is replaced, never duplicated
                plugin.items().removeAll(t);
                if (!plugin.items().give(t, type)) {
                    plugin.msg(sender, "&c" + t.getName() + " has no free inventory slot.");
                    plugin.msg(t, "&cFree an inventory slot and claim your kit again.");
                    plugin.later(() -> plugin.syncMace(t));
                    return true;
                }
                plugin.later(() -> plugin.syncMace(t));
                plugin.msg(sender, "Gave the " + type.display() + " Mace to " + t.getName() + ".");
            }
            case "remove" -> {
                if (!admin(sender)) return true;
                if (args.length < 2) {
                    plugin.msg(sender, "Usage: /macesmp remove <player>");
                    return true;
                }
                Player t = Bukkit.getPlayerExact(args[1]);
                if (t == null) { plugin.msg(sender, "&cPlayer not online."); return true; }
                int n = plugin.items().removeAll(t);
                plugin.later(() -> plugin.syncMace(t));
                plugin.msg(sender, "Removed " + n + " Mace(s) from " + t.getName() + ".");
            }
            case "status" -> {
                if (!admin(sender)) return true;
                status(sender);
            }
            case "pack" -> {
                if (!admin(sender)) return true;
                plugin.msg(sender, "Pack url: &f" + plugin.getConfig().getString("resource-pack.url", "(none)"));
                plugin.msg(sender, "Custom models: &f" + plugin.getConfig().getBoolean("resource-pack.custom-models", true)
                        + "&7, send on join: &f" + plugin.getConfig().getBoolean("resource-pack.send-on-join", true));
                if (sender instanceof Player p) {
                    plugin.sendPack(p);
                    plugin.msg(sender, "Pack sent to you again. Failures are reported here and in the console.");
                }
            }
            case "reload" -> {
                if (!admin(sender)) return true;
                plugin.reload();
                plugin.msg(sender, "Configuration reloaded.");
            }
            default -> help(sender);
        }
        return true;
    }

    /** Online players per ability. */
    private void status(CommandSender s) {
        plugin.msg(s, "&6Maces in use right now:");
        for (AbilityType t : AbilityType.values()) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (plugin.items().hasAbilityMace(p, t)) names.add(p.getName());
            }
            s.sendMessage(Txt.c(t.color() + "&l" + t.display() + " &8(" + names.size() + ")&7 "
                    + (names.isEmpty() ? "-" : String.join(", ", names))));
        }
    }

    private String abilityNames() {
        List<String> n = new ArrayList<>();
        for (AbilityType t : AbilityType.values()) n.add(t.name().toLowerCase(Locale.ROOT));
        return String.join(", ", n);
    }

    private void help(CommandSender s) {
        plugin.msg(s, "&6MaceSMP FFA &7commands:");
        s.sendMessage(Txt.c("&e/trust <add|remove|list> [player] &7- manage trusted players"));
        s.sendMessage(Txt.c("&e/cooldown &7- show your cooldowns"));
        if (s.hasPermission("macesmp.admin")) {
            s.sendMessage(Txt.c("&c/macesmp give <player> <ability> &7- give a Mace (replaces their current one). Use it in PlayerKits."));
            s.sendMessage(Txt.c("&c/macesmp remove <player> &7- remove a player's Mace"));
            s.sendMessage(Txt.c("&c/macesmp status &7- which online players use which ability"));
            s.sendMessage(Txt.c("&c/macesmp pack &7- resend the texture pack to yourself and show its settings"));
            s.sendMessage(Txt.c("&c/macesmp reload"));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (!sender.hasPermission("macesmp.admin")) return out;
        if (args.length == 1) {
            for (String s : ADMIN_SUBS) if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) out.add(s);
            return out;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        String cur = args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> options = new ArrayList<>();
        if (args.length == 2 && (sub.equals("give") || sub.equals("remove"))) {
            for (Player p : Bukkit.getOnlinePlayers()) options.add(p.getName());
        } else if (args.length == 3 && sub.equals("give")) {
            for (AbilityType t : AbilityType.values()) options.add(t.name().toLowerCase(Locale.ROOT));
        }
        for (String o : options) if (o.toLowerCase(Locale.ROOT).startsWith(cur)) out.add(o);
        return out;
    }
}
