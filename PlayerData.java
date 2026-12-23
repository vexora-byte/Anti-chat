package com.vexora.ac;

import org.bukkit.Location;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PlayerData {

    public final UUID uuid;
    public final String name;

    public final Map<String, Double> vl = new HashMap<>();
    public final Map<String, Double> buffers = new HashMap<>();
    public final Map<String, Long> lastAlert = new HashMap<>();
    public final Map<String, Integer> flagWindows = new HashMap<>();

    public boolean alertsOff;
    public boolean bypass;
    public long permChecked;
    public long lastFlag;
    public long exemptUntil;
    public long airExemptUntil;

    // hareket
    public long lastMoveTime;
    public double timerBalance;
    public int airTicks;
    public double groundY = Double.NaN;
    public boolean wasGround = true;
    public Location lastSafe;
    public int nofallMismatch;
    public int jesusTicks;

    // savas
    public final Deque<Long> clicks = new ArrayDeque<>();
    public final Map<UUID, Long> recentTargets = new HashMap<>();

    // dunya
    public final Deque<Long> breakTimes = new ArrayDeque<>();
    public final Deque<Long> placeTimes = new ArrayDeque<>();
    public Location digLoc;
    public long digStart;
    public int baseMined;
    public int rareMined;
    public long xrayWindowStart = System.currentTimeMillis();

    public PlayerData(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    public double buffer(String key) {
        return buffers.getOrDefault(key, 0.0);
    }

    public double addBuffer(String key, double amount) {
        double n = Math.max(0.0, buffer(key) + amount);
        buffers.put(key, n);
        return n;
    }

    public void resetBuffer(String key) {
        buffers.remove(key);
    }

    public void exempt(long now, long ms) {
        exemptUntil = Math.max(exemptUntil, now + ms);
    }

    public void airExempt(long now, long ms) {
        airExemptUntil = Math.max(airExemptUntil, now + ms);
    }

    public void resetMovement(double y) {
        airTicks = 0;
        groundY = y;
        wasGround = true;
        timerBalance = 0.0;
        nofallMismatch = 0;
        jesusTicks = 0;
        buffers.remove("speed");
    }
}
