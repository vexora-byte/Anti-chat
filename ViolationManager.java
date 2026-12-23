package com.vexora.ac;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class ViolationManager {

    private final VexoraAC plugin;

    public ViolationManager(VexoraAC plugin) {
        this.plugin = plugin;
    }

    public void flag(Player p, String check, double add, String info) {
        FileConfiguration cfg = plugin.getConfig();
        String path = "checks." + check;
        if (!cfg.getBoolean(path + ".enabled", true)) {
            return;
        }
        PlayerData d = plugin.data(p);
        long now = System.currentTimeMillis();
        d.lastFlag = now;

        double vl = d.vl.merge(check, add, Double::sum);
        double banVl = cfg.getDouble(path + ".ban-vl", 20.0);

        Long last = d.lastAlert.get(check);
        if (last == null || now - last >= 1000L) {
            d.lastAlert.put(check, now);
            d.flagWindows.merge(check, 1, Integer::sum);
            sendAlert(p, check, vl, banVl, info);
        }

        boolean alertOnly = cfg.getBoolean(path + ".alert-only", false);
        int minWindows = cfg.getInt("settings.min-flag-seconds", 3);
        if (!alertOnly
                && cfg.getBoolean("settings.auto-ban", true)
                && vl >= banVl
                && d.flagWindows.getOrDefault(check, 0) >= minWindows) {
            plugin.bans().ban(p.getUniqueId(), p.getName(), check, info, true);
        }
    }

    private void sendAlert(Player p, String check, double vl, double banVl, String info) {
        FileConfiguration cfg = plugin.getConfig();
        String raw = cfg.getString("messages.alert", "%prefix%&f%player% &7supheli: &c%check% &8(&7VL &f%vl%&7/&f%banvl%&8) &7%info%")
                .replace("%prefix%", cfg.getString("prefix", ""))
                .replace("%player%", p.getName())
                .replace("%check%", check.toUpperCase(Locale.ROOT))
                .replace("%vl%", String.format(Locale.ROOT, "%.1f", vl))
                .replace("%banvl%", String.format(Locale.ROOT, "%.0f", banVl))
                .replace("%info%", info)
                .replace("%ping%", String.valueOf(p.getPing()));
        Component msg = Util.c(raw);
        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (!staff.hasPermission("vexorac.alerts")) {
                continue;
            }
            if (plugin.data(staff).alertsOff) {
                continue;
            }
            staff.sendMessage(msg);
        }
        plugin.getLogger().info(Util.strip(raw));
    }
}
