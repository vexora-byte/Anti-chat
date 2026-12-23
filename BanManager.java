package com.vexora.ac;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class BanManager {

    public record Entry(String name, String check, String info, long time) {
    }

    private final VexoraAC plugin;
    private final File file;
    private final Map<UUID, Entry> bans = new ConcurrentHashMap<>();
    private volatile List<String> screenLines = new ArrayList<>();
    private YamlConfiguration yaml = new YamlConfiguration();

    public BanManager(VexoraAC plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        this.file = new File(plugin.getDataFolder(), "bans.yml");
        load();
    }

    public void load() {
        yaml = YamlConfiguration.loadConfiguration(file);
        bans.clear();
        ConfigurationSection sec = yaml.getConfigurationSection("bans");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                try {
                    UUID id = UUID.fromString(key);
                    bans.put(id, new Entry(
                            sec.getString(key + ".name", "?"),
                            sec.getString(key + ".check", "cheat"),
                            sec.getString(key + ".info", ""),
                            sec.getLong(key + ".time", 0L)));
                } catch (IllegalArgumentException ignored) {
                    // bozuk kayit
                }
            }
        }
        screenLines = new ArrayList<>(plugin.getConfig().getStringList("ban-screen"));
    }

    public boolean isBanned(UUID id) {
        return bans.containsKey(id);
    }

    public Map<UUID, Entry> all() {
        return bans;
    }

    public Component screen(UUID id) {
        Entry e = bans.get(id);
        if (e == null) {
            e = new Entry("?", "cheat", "", 0L);
        }
        return screen(e);
    }

    private Component screen(Entry e) {
        String text = String.join("\n", screenLines)
                .replace("%check%", e.check().toUpperCase(Locale.ROOT))
                .replace("%player%", e.name())
                .replace("%info%", e.info());
        return Util.c(text);
    }

    public boolean ban(UUID id, String name, String check, String info, boolean broadcast) {
        if (bans.containsKey(id)) {
            return false;
        }
        Entry e = new Entry(name, check, info, System.currentTimeMillis());
        bans.put(id, e);
        yaml.set("bans." + id + ".name", e.name());
        yaml.set("bans." + id + ".check", e.check());
        yaml.set("bans." + id + ".info", e.info());
        yaml.set("bans." + id + ".time", e.time());
        save();

        Player online = Bukkit.getPlayer(id);
        if (online != null) {
            Component s = screen(e);
            Bukkit.getScheduler().runTask(plugin, () -> online.kick(s));
        }
        if (broadcast && plugin.getConfig().getBoolean("settings.broadcast-ban", true)) {
            String msg = plugin.getConfig()
                    .getString("messages.ban-broadcast", "&c&lANTI CHEAT &8» &f%player% &7yasaklandi.")
                    .replace("%player%", name)
                    .replace("%check%", check.toUpperCase(Locale.ROOT));
            Bukkit.getServer().broadcast(Util.c(msg));
        }
        plugin.getLogger().warning("[BAN] " + name + " (" + id + ") sebep=" + check + " " + info);
        return true;
    }

    public boolean unban(String nameOrUuid) {
        UUID target = null;
        for (Map.Entry<UUID, Entry> en : bans.entrySet()) {
            if (en.getValue().name().equalsIgnoreCase(nameOrUuid) || en.getKey().toString().equalsIgnoreCase(nameOrUuid)) {
                target = en.getKey();
                break;
            }
        }
        if (target == null) {
            return false;
        }
        bans.remove(target);
        yaml.set("bans." + target, null);
        save();
        return true;
    }

    private synchronized void save() {
        try {
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("bans.yml kaydedilemedi: " + ex.getMessage());
        }
    }
}
