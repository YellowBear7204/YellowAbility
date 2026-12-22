package kr.yellowbear.yellowability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;

/** 직접 정한 시작 위치들 (config.yml 의 시작위치목록, "월드;x;y;z;yaw;pitch") */
public final class StartPoints {
    private StartPoints() {}
    static final String KEY = "시작위치목록";

    public static List<String> raw(FileConfiguration c) { return new ArrayList<>(c.getStringList(KEY)); }

    public static String encode(Location l) {
        return l.getWorld().getName() + ";" + round(l.getX()) + ";" + round(l.getY()) + ";" + round(l.getZ()) + ";" + round(l.getYaw()) + ";" + round(l.getPitch());
    }
    private static double round(double v) { return Math.round(v * 100) / 100.0; }

    /** 읽지 못하거나 월드가 없으면 null */
    public static Location decode(String s) {
        String[] p = s.split(";");
        if (p.length < 6) return null;
        World w = Bukkit.getWorld(p[0]);
        if (w == null) return null;
        try { return new Location(w, Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]), Float.parseFloat(p[4]), Float.parseFloat(p[5])); }
        catch (NumberFormatException e) { return null; }
    }

    /** 이 월드의 위치만 */
    public static List<Location> list(FileConfiguration c, World w) {
        List<Location> out = new ArrayList<>();
        for (String s : c.getStringList(KEY)) { Location l = decode(s); if (l != null && l.getWorld() == w) out.add(l); }
        return out;
    }
}
