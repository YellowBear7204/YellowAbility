package kr.yellowbear.yellowability;

import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.*;

/** 기록.yml : 플레이어별 우승·처치·참가 수와 경기 기록 */
public class RecordManager {
    private final File file;
    private final YamlConfiguration data;

    public RecordManager(YellowAbility plugin) {
        file = new File(plugin.getDataFolder(), "기록.yml");
        data = YamlConfiguration.loadConfiguration(file);
    }

    /** 어시스트 누적 */
    public void addAssists(Map<UUID, Integer> assists) {
        for (Map.Entry<UUID, Integer> e : assists.entrySet()) { String k = "플레이어." + e.getKey() + ".어시스트"; data.set(k, data.getInt(k) + e.getValue()); }
        save();
    }

    public void saveMatch(String mode, Map<UUID, String> names, Map<UUID, Integer> kills,
                          Map<UUID, String> abilities, Collection<UUID> winners, long seconds) {
        for (Map.Entry<UUID, String> e : names.entrySet()) {
            String base = "플레이어." + e.getKey() + ".";
            data.set(base + "이름", e.getValue());
            data.set(base + "참가", data.getInt(base + "참가") + 1);
            data.set(base + "처치", data.getInt(base + "처치") + kills.getOrDefault(e.getKey(), 0));
            if (winners.contains(e.getKey())) data.set(base + "우승", data.getInt(base + "우승") + 1);
            String ab = abilities.get(e.getKey());
            if (ab != null) ab = ab.replace('.', '·'); // 점이 있으면 yml 에서 칸이 나뉨
            if (ab != null) data.set(base + "능력사용." + ab, data.getInt(base + "능력사용." + ab) + 1);
        }
        List<String> win = new ArrayList<>();
        for (UUID w : winners) win.add(names.getOrDefault(w, "?") + "(" + abilities.getOrDefault(w, "?") + ")");
        List<String> hist = data.getStringList("경기기록");
        hist.add(new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date()) + " | " + mode + " | " + names.size()
                + "명 | 우승: " + String.join(", ", win) + " | " + seconds / 60 + "분 " + seconds % 60 + "초");
        data.set("경기기록", hist);
        save();
    }

    public void show(CommandSender to, String name) {
        ConfigurationSection s = data.getConfigurationSection("플레이어");
        if (s != null) for (String id : s.getKeys(false)) {
            if (!name.equalsIgnoreCase(s.getString(id + ".이름"))) continue;
            String fav = "-";
            ConfigurationSection u = s.getConfigurationSection(id + ".능력사용");
            if (u != null) fav = u.getKeys(false).stream().max(Comparator.comparingInt(u::getInt)).orElse("-");
            Msg.send(to, "§e" + name + "§f 기록: 우승 " + s.getInt(id + ".우승") + " / 처치 " + s.getInt(id + ".처치")
                    + " / 참가 " + s.getInt(id + ".참가") + " / 많이 쓴 능력 " + fav);
            return;
        }
        Msg.send(to, "§7" + name + "의 기록이 없어요.");
    }

    public void top(CommandSender to) {
        ConfigurationSection s = data.getConfigurationSection("플레이어");
        if (s == null) { Msg.send(to, "§7아직 기록이 없어요."); return; }
        List<String> ids = new ArrayList<>(s.getKeys(false));
        ids.sort((a, b) -> s.getInt(b + ".우승") != s.getInt(a + ".우승")
                ? s.getInt(b + ".우승") - s.getInt(a + ".우승") : s.getInt(b + ".처치") - s.getInt(a + ".처치"));
        Msg.send(to, "§6=== 우승 순위 ===");
        for (int i = 0; i < Math.min(10, ids.size()); i++) {
            String id = ids.get(i);
            to.sendMessage("§e" + (i + 1) + ". §f" + s.getString(id + ".이름") + " §7- 우승 " + s.getInt(id + ".우승")
                    + ", 처치 " + s.getInt(id + ".처치"));
        }
    }

    private void save() {
        try { data.save(file); } catch (IOException ignored) {}
    }
}
