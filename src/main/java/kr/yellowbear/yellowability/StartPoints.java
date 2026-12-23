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

    /** 1.0.1: 시작 위치마다 이름 ("월드;x;y;z;yaw;pitch;이름"). 이름이 없는 옛 위치는 순서대로 "1","2"…로 채워 돌려줌 */
    public static List<String> raw(FileConfiguration c) {
        List<String> l = new ArrayList<>(c.getStringList(KEY));
        java.util.Set<String> used = new java.util.HashSet<>();
        for (String s : l) { String n = name(s); if (n != null) used.add(n.toLowerCase()); }
        for (int i = 0; i < l.size(); i++) if (name(l.get(i)) == null) {
            int k = i + 1; while (used.contains(String.valueOf(k))) k++;
            used.add(String.valueOf(k)); l.set(i, withName(l.get(i), String.valueOf(k)));
        }
        return l;
    }

    /** 이름이 없던 옛 목록을 이름 붙은 목록으로 바꿔 저장 (바뀌었으면 true) */
    public static boolean migrate(FileConfiguration c) {
        List<String> before = c.getStringList(KEY), after = raw(c);
        if (before.equals(after)) return false;
        c.set(KEY, after); return true;
    }

    /** 위치의 이름 (없으면 null) */
    public static String name(String s) { String[] p = s.split(";", -1); return p.length >= 7 && !p[6].isBlank() ? p[6] : null; }

    public static String withName(String s, String name) {
        String[] p = s.split(";", -1);
        return String.join(";", java.util.Arrays.copyOf(p, 6)) + ";" + name;
    }

    /** 이름으로 찾기 (대소문자 무시, 없으면 -1) */
    public static int find(List<String> l, String name) {
        for (int i = 0; i < l.size(); i++) { String n = name(l.get(i)); if (n != null && n.equalsIgnoreCase(name)) return i; }
        return -1;
    }

    /** 비어 있는 가장 작은 번호 이름 */
    public static String nextNumber(List<String> l) {
        int k = 1; while (find(l, String.valueOf(k)) >= 0) k++;
        return String.valueOf(k);
    }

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
