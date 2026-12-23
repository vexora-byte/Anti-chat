package com.vexora.ac;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class ACCommand implements TabExecutor {

    private final VexoraAC plugin;

    public ACCommand(VexoraAC plugin) {
        this.plugin = plugin;
    }

    private void msg(CommandSender s, String text) {
        s.sendMessage(Util.c(plugin.getConfig().getString("prefix", "") + text));
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (!s.hasPermission("vexorac.admin")) {
            msg(s, "&cBu komut icin yetkin yok.");
            return true;
        }
        if (a.length == 0) {
            help(s);
            return true;
        }
        switch (a[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> {
                plugin.reloadAll();
                msg(s, "&aAyarlar ve ban listesi yenilendi.");
            }
            case "alerts" -> {
                if (!(s instanceof Player p)) {
                    msg(s, "&cBu komutu sadece oyuncular kullanabilir.");
                } else {
                    PlayerData d = plugin.data(p);
                    d.alertsOff = !d.alertsOff;
                    msg(s, d.alertsOff ? "&7Hile uyarilari &ckapatildi." : "&7Hile uyarilari &aacildi.");
                }
            }
            case "info" -> {
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
                if (t == null) {
                    msg(s, "&cKullanim: /vac info <oyuncu> &7(oyuncu cevrimici olmali)");
                } else {
                    PlayerData d = plugin.data(t);
                    msg(s, "&f" + t.getName() + " &7| Ping: &f" + t.getPing());
                    if (d.vl.isEmpty()) {
                        msg(s, "&7Su an ihlal puani yok.");
                    }
                    for (Map.Entry<String, Double> en : d.vl.entrySet()) {
                        msg(s, "&8- &c" + en.getKey() + " &7VL: &f" + String.format(Locale.ROOT, "%.1f", en.getValue()));
                    }
                }
            }
            case "reset" -> {
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
                if (t == null) {
                    msg(s, "&cKullanim: /vac reset <oyuncu>");
                } else {
                    PlayerData d = plugin.data(t);
                    d.vl.clear();
                    d.flagWindows.clear();
                    d.buffers.clear();
                    msg(s, "&f" + t.getName() + " &7icin ihlal puanlari sifirlandi.");
                }
            }
            case "ban" -> {
                if (a.length < 2) {
                    msg(s, "&cKullanim: /vac ban <oyuncu> [sebep]");
                } else {
                    String reason = a.length > 2 ? String.join(" ", java.util.Arrays.copyOfRange(a, 2, a.length)) : "manual";
                    Player online = Bukkit.getPlayerExact(a[1]);
                    OfflinePlayer op = online != null ? online : Bukkit.getOfflinePlayer(a[1]);
                    String name = op.getName() != null ? op.getName() : a[1];
                    boolean ok = plugin.bans().ban(op.getUniqueId(), name, reason, "yetkili: " + s.getName(), true);
                    msg(s, ok ? "&f" + name + " &7yasaklandi." : "&eBu oyuncu zaten yasakli.");
                }
            }
            case "unban" -> {
                if (a.length < 2) {
                    msg(s, "&cKullanim: /vac unban <oyuncu>");
                } else {
                    boolean ok = plugin.bans().unban(a[1]);
                    msg(s, ok ? "&f" + a[1] + " &7yasagi kaldirildi." : "&cBu isimde yasakli oyuncu bulunamadi.");
                }
            }
            case "bans" -> {
                if (plugin.bans().all().isEmpty()) {
                    msg(s, "&7Yasakli oyuncu yok.");
                }
                for (Map.Entry<UUID, BanManager.Entry> en : plugin.bans().all().entrySet()) {
                    BanManager.Entry b = en.getValue();
                    msg(s, "&f" + b.name() + " &8- &c" + b.check().toUpperCase(Locale.ROOT) + " &8- &7" + b.info());
                }
            }
            default -> help(s);
        }
        return true;
    }

    private void help(CommandSender s) {
        msg(s, "&7Komutlar:");
        s.sendMessage(Util.c("&e/vac reload &8- &7ayarlari yenile"));
        s.sendMessage(Util.c("&e/vac alerts &8- &7uyarilari ac/kapat"));
        s.sendMessage(Util.c("&e/vac info <oyuncu> &8- &7ihlal puanlarini goster"));
        s.sendMessage(Util.c("&e/vac reset <oyuncu> &8- &7ihlal puanlarini sifirla"));
        s.sendMessage(Util.c("&e/vac ban <oyuncu> [sebep] &8- &7elle yasakla"));
        s.sendMessage(Util.c("&e/vac unban <oyuncu> &8- &7yasagi kaldir"));
        s.sendMessage(Util.c("&e/vac bans &8- &7yasakli listesi"));
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        if (!s.hasPermission("vexorac.admin")) {
            return List.of();
        }
        if (a.length == 1) {
            return filter(List.of("reload", "alerts", "info", "reset", "ban", "unban", "bans"), a[0]);
        }
        if (a.length == 2) {
            String sub = a[0].toLowerCase(Locale.ROOT);
            if (sub.equals("info") || sub.equals("reset") || sub.equals("ban")) {
                List<String> names = new ArrayList<>();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    names.add(p.getName());
                }
                return filter(names, a[1]);
            }
            if (sub.equals("unban")) {
                List<String> names = new ArrayList<>();
                for (BanManager.Entry en : plugin.bans().all().values()) {
                    names.add(en.name());
                }
                return filter(names, a[1]);
            }
        }
        return List.of();
    }

    private List<String> filter(List<String> list, String prefix) {
        List<String> out = new ArrayList<>();
        for (String x : list) {
            if (x.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))) {
                out.add(x);
            }
        }
        return out;
    }
}
