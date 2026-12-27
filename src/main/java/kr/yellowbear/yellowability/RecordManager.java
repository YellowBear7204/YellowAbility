package kr.yellowbear.yellowability;

import kr.yellowbear.yellowability.ability.Ability;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * 기록.yml : 플레이어별 우승·처치·어시스트·참가 수, 능력별 경기 수와 경기 기록.
 * 1.2.1: 능력별 경기 수는 id 로 (능력횟수.<id>, 능력최근.<id> = 몇 번째 경기에서 마지막으로 썼는지).
 * 예전 능력사용.<이름> 은 읽을 때 한 번 id 로 옮기고 (능력이전: true) 원래 값은 그대로 둠.
 */
public class RecordManager {
    private final YellowAbility plugin;
    private final File file;
    private YamlConfiguration data;

    public RecordManager(YellowAbility plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "기록.yml");
        data = YamlConfiguration.loadConfiguration(file);
        migrateStats();
    }

    /** 1.3.2: 능력통계 에 남은 옛 id(예: vampnight) 를 새 id 로 합침 */
    private void migrateStats() {
        int ver = data.getInt("이름버전", 0);
        if (ver >= kr.yellowbear.yellowability.AbilityManager.NAME_VERSION) return; // 1.4.0: 한 번만 (두 번 옮겨지지 않게)
        kr.yellowbear.yellowability.AbilityManager.backup("기록.yml");
        if (ver >= 140) { reuse160(); data.set("이름버전", kr.yellowbear.yellowability.AbilityManager.NAME_VERSION); save(); return; }
        // 1.6.1: 1.4.0 이전 파일은 옛 이름 옮기기(tracker → pathfinder)를 먼저 하고 남은 것을 뗌 (아래 끝에서 reuse160)
        for (Map.Entry<String, String> r : kr.yellowbear.yellowability.AbilityManager.RENAMED.entrySet()) {
            String o = "능력통계." + r.getKey(), n = "능력통계." + r.getValue();
            if (!data.isConfigurationSection(o)) continue;
            for (String k : List.of("판", "처치", "우승")) data.set(n + "." + k, data.getInt(n + "." + k) + data.getInt(o + "." + k));
            data.set(o, null);
        }
        // 1.4.0: 플레이어마다 쌓인 능력 횟수·최근 경기도 지금 id 로
        ConfigurationSection ps = data.getConfigurationSection("플레이어");
        if (ps != null) for (String id : ps.getKeys(false)) {
            String base = "플레이어." + id + ".";
            for (Map.Entry<String, String> r : kr.yellowbear.yellowability.AbilityManager.RENAMED.entrySet()) {
                String oc = base + "능력횟수." + r.getKey(), orr = base + "능력최근." + r.getKey();
                if (data.contains(oc)) { data.set(base + "능력횟수." + r.getValue(), data.getInt(base + "능력횟수." + r.getValue()) + data.getInt(oc)); data.set(oc, null); }
                if (data.contains(orr)) { data.set(base + "능력최근." + r.getValue(), Math.max(data.getInt(base + "능력최근." + r.getValue()), data.getInt(orr))); data.set(orr, null); }
            }
        }
        reuse160();
        data.set("이름버전", kr.yellowbear.yellowability.AbilityManager.NAME_VERSION);
        save();
    }

    /** 1.6.0: 옛 swamp·tracker 기록을 옛능력통계 로 떼어 냄 (새 늪·추적자 통계에 섞이지 않게) */
    private void reuse160() {
        for (String id : kr.yellowbear.yellowability.AbilityManager.REUSED) {
            String o = "능력통계." + id;
            if (data.isConfigurationSection(o)) { data.set("옛능력통계." + id, data.getConfigurationSection(o).getValues(true)); data.set(o, null); }
        }
        ConfigurationSection ps = data.getConfigurationSection("플레이어");
        if (ps != null) for (String pid : ps.getKeys(false)) for (String id : kr.yellowbear.yellowability.AbilityManager.REUSED)
            for (String k : List.of("능력횟수.", "능력최근.")) {
                String o = "플레이어." + pid + "." + k + id;
                if (data.contains(o)) { data.set("플레이어." + pid + ".옛" + k + id, data.get(o)); data.set(o, null); }
            }
    }

    /** 어시스트 누적 */
    public void addAssists(Map<UUID, Integer> assists) {
        for (Map.Entry<UUID, Integer> e : assists.entrySet()) { String k = "플레이어." + e.getKey() + ".어시스트"; data.set(k, data.getInt(k) + e.getValue()); }
        save();
    }

    static final int MAX_HISTORY = 200;

    public void saveMatch(String mode, Map<UUID, String> names, Map<UUID, Integer> kills,
                          Map<UUID, String> abilities, Collection<UUID> winners, long seconds) { saveMatch(mode, names, kills, abilities, winners, seconds, false); }

    /** 1.6.6: noOutcome = 탈락을 끈 판 (승패 없음). 참가·킬·능력 판 수만 쌓고, 능력 우승률 계산에서는 뺌 */
    public void saveMatch(String mode, Map<UUID, String> names, Map<UUID, Integer> kills,
                          Map<UUID, String> abilities, Collection<UUID> winners, long seconds, boolean noOutcome) {
        int no = Math.max(data.getInt("경기번호"), lastMatchFileNo()) + 1; // 1.6.4: 통계를 초기화해도 경기 파일 번호가 00001부터 다시 겹치지 않게 이어서
        data.set("경기번호", no);
        for (Map.Entry<UUID, String> e : names.entrySet()) {
            String base = "플레이어." + e.getKey() + ".";
            migrate(e.getKey().toString());
            data.set(base + "이름", e.getValue());
            data.set(base + "참가", data.getInt(base + "참가") + 1);
            data.set(base + "처치", data.getInt(base + "처치") + kills.getOrDefault(e.getKey(), 0));
            if (winners.contains(e.getKey())) data.set(base + "우승", data.getInt(base + "우승") + 1);
            String ab = abilities.get(e.getKey());
            Ability a = ab == null ? null : plugin.abilities().find(org.bukkit.ChatColor.stripColor(ab));
            if (a != null) {
                data.set(base + "능력횟수." + a.id, data.getInt(base + "능력횟수." + a.id) + 1);
                data.set(base + "능력최근." + a.id, no);
                // 1.3.1: 능력별 우승·킬 (이번 버전부터 쌓임)
                String s = "능력통계." + a.id + ".";
                data.set(s + "판", data.getInt(s + "판") + 1);
                data.set(s + "처치", data.getInt(s + "처치") + kills.getOrDefault(e.getKey(), 0));
                if (winners.contains(e.getKey())) data.set(s + "우승", data.getInt(s + "우승") + 1);
                if (noOutcome) data.set(s + "승패없음", data.getInt(s + "승패없음") + 1);
            }
        }
        List<String> win = new ArrayList<>();
        for (UUID w : winners) win.add(names.getOrDefault(w, "?") + "(" + abilities.getOrDefault(w, "?") + ")");
        List<String> hist = data.getStringList("경기기록");
        hist.add(new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date()) + " | " + mode + " | " + names.size()
                + "명 | " + (noOutcome ? "승패 없음 (탈락 끔)" : "우승: " + String.join(", ", win)) + " | " + seconds / 60 + "분 " + seconds % 60 + "초");
        // 1.6.1: 경기 기록 줄은 최근 200경기만 (우승·처치·참가 합계는 플레이어별로 따로 쌓여서 줄지 않음)
        if (hist.size() > MAX_HISTORY) hist = new ArrayList<>(hist.subList(hist.size() - MAX_HISTORY, hist.size()));
        data.set("경기기록", hist);
        save();
    }

    /** 1.6.4: 경기 파일 한 줄 (플레이어 한 명) */
    public record Row(String name, String abilityId, String ability, String grade, String team, int kills, int assists, int rank, long aliveSec, boolean win, Integer deaths) {
        public Row(String name, String abilityId, String ability, String grade, String team, int kills, int assists, int rank, long aliveSec, boolean win) { this(name, abilityId, ability, grade, team, kills, assists, rank, aliveSec, win, null); }
    }

    public int matchFileMax() { return Math.max(10, Math.min(5000, plugin.getConfig().getInt("경기파일.최대", 500))); }
    private File matchDir() { return new File(plugin.getDataFolder(), "경기기록"); }

    /** 1.6.4: 경기기록 폴더에 있는 파일 중 가장 큰 번호 (없으면 0) */
    private int lastMatchFileNo() {
        String[] n = matchDir().list((d, x) -> x.endsWith(".yml"));
        int max = 0;
        if (n != null) for (String x : n) { int u = x.indexOf('_'); if (u > 0) try { max = Math.max(max, Integer.parseInt(x.substring(0, u))); } catch (NumberFormatException ignored) {} }
        return max;
    }
    public int matchFileCount() { File[] f = matchDir().listFiles((d, n) -> n.endsWith(".yml")); return f == null ? 0 : f.length; }

    /** 1.6.4: 능력별 평균 순위를 쌓고, 켜져 있으면 경기기록/번호_날짜.yml 로 남김 (saveMatch 다음에 부름) */
    public void saveMatchFile(String mode, List<Row> rows, long seconds) { saveMatchFile(mode, rows, seconds, false); }

    /** 1.6.6: noOutcome = 탈락을 끈 판. 순위는 킬 순이라 능력별 평균 순위·상위 % 에는 넣지 않음 */
    public void saveMatchFile(String mode, List<Row> rows, long seconds, boolean noOutcome) {
        if (!noOutcome) for (Row r : rows) if (r.abilityId() != null) {
            String b = "능력통계." + r.abilityId() + ".";
            data.set(b + "순위판", data.getInt(b + "순위판") + 1);
            data.set(b + "순위합", data.getInt(b + "순위합") + r.rank());
            data.set(b + "생존합", data.getLong(b + "생존합") + r.aliveSec());
            // 1.6.6: 상위 % = 순위 ÷ 인원 × 100 (4인전 1위 25%, 12인전 1위 약 8%)
            data.set(b + "상위판", data.getInt(b + "상위판") + 1);
            data.set(b + "상위합", data.getDouble(b + "상위합") + 100.0 * r.rank() / Math.max(1, rows.size()));
        }
        save();
        if (!plugin.getConfig().getBoolean("경기파일.사용", true)) return;
        int no = data.getInt("경기번호");
        Date now = new Date();
        File dir = matchDir();
        if (!dir.isDirectory() && !dir.mkdirs()) { plugin.getLogger().warning("경기기록 폴더를 만들지 못했어요."); return; }
        File f = new File(dir, String.format("%05d", no) + "_" + new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(now) + ".yml");
        List<Row> sorted = new ArrayList<>(rows);
        sorted.sort(Comparator.comparingInt(Row::rank).thenComparing(Row::name));
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(noOutcome
                ? List.of("YellowAbility 경기 기록 (탈락 끔: 승패 없음). 순위 = 킬 많은 순 (같으면 어시스트 많은 순, 그다음 죽은 횟수 적은 순)")
                : List.of("YellowAbility 경기 기록. 순위 1 = 우승 (팀전은 이긴 팀 전원), 생존초 = 게임 시작부터 탈락까지 (끝까지 살면 끝날 때까지)"));
        y.set("경기번호", no);
        y.set("날짜", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(now));
        y.set("플러그인버전", plugin.getDescription().getVersion());
        y.set("모드", mode);
        if (noOutcome) y.set("탈락", "끔 (승패 없음)");
        y.set("인원", rows.size());
        y.set("경기시간초", seconds);
        List<String> win = new ArrayList<>();
        for (Row r : sorted) if (r.win()) win.add(r.name());
        y.set("우승", noOutcome ? List.of("없음 (탈락 끔)") : win.isEmpty() ? List.of("없음") : win);
        List<Map<String, Object>> list = new ArrayList<>();
        for (Row r : sorted) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("순위", r.rank()); m.put("이름", r.name());
            if (r.team() != null) m.put("팀", r.team());
            m.put("능력", r.ability()); m.put("능력id", r.abilityId() == null ? "?" : r.abilityId()); m.put("등급", r.grade());
            m.put("킬", r.kills()); m.put("어시스트", r.assists());
            if (r.deaths() != null) m.put("죽음", r.deaths());
            if (!noOutcome) m.put("생존초", r.aliveSec());
            if (!noOutcome) m.put("우승", r.win());
            list.add(m);
        }
        y.set("참가자", list);
        try { y.save(f); } catch (IOException e) { plugin.getLogger().warning("경기 기록 파일을 쓰지 못했어요: " + e.getMessage()); return; }
        File[] all = dir.listFiles((d, n) -> n.endsWith(".yml"));
        int max = matchFileMax();
        if (all != null && all.length > max) { // 최대 개수를 넘으면 오래된 것부터
            Arrays.sort(all, Comparator.comparingLong(File::lastModified).thenComparing(File::getName));
            for (int i = 0; i < all.length - max; i++) if (!all[i].delete()) plugin.getLogger().warning("오래된 경기 기록 파일을 지우지 못했어요: " + all[i].getName());
        }
    }

    /** 예전 능력사용.<이름> → 능력횟수.<id> (한 번만). 지금 없는 능력(예: 마법사)은 옮기지 않음 */
    private void migrate(String id) {
        String base = "플레이어." + id + ".";
        // 1.4.0: 옛 id 로 쌓인 횟수·최근 경기는 켤 때 migrateStats 에서 한 번에 옮김
        if (data.getBoolean(base + "능력이전")) return;
        ConfigurationSection old = data.getConfigurationSection(base + "능력사용");
        if (old != null) for (String n : old.getKeys(false)) {
            // 1.6.1: 옛 늪·추적자(1.3.x) 횟수는 새 늪·추적자에 더하지 않음 (옛 추적자는 지금 길잡이)
            if (kr.yellowbear.yellowability.AbilityManager.REUSED_KO.contains(n.replace(" ", "")) || "swamp".equalsIgnoreCase(n)) {
                if ("추적자".equals(n.replace(" ", ""))) { Ability pf = plugin.abilities().find("pathfinder"); if (pf != null) data.set(base + "능력횟수." + pf.id, data.getInt(base + "능력횟수." + pf.id) + old.getInt(n)); }
                continue;
            }
            Ability a = kr.yellowbear.yellowability.AbilityManager.RENAMED.containsKey(n.toLowerCase(java.util.Locale.ROOT)) ? null : plugin.abilities().find(n.replace('·', '.')); // 1.6.0: tracker 같은 옛 id 는 옛 뜻으로
            if (a == null && !kr.yellowbear.yellowability.AbilityManager.RENAMED.containsKey(n.toLowerCase(java.util.Locale.ROOT))) a = plugin.abilities().find(n);
            if (a == null) a = plugin.abilities().find(kr.yellowbear.yellowability.AbilityManager.renamed(n.replace('·', '.'))); // 1.4.0: 옛 이름은 옮길 때만
            if (a == null) continue;
            data.set(base + "능력횟수." + a.id, data.getInt(base + "능력횟수." + a.id) + old.getInt(n));
        }
        if (data.isConfigurationSection("플레이어." + id)) data.set(base + "능력이전", true);
    }

    private String idOf(String name) {
        ConfigurationSection s = data.getConfigurationSection("플레이어");
        if (s != null) for (String id : s.getKeys(false)) if (name.equalsIgnoreCase(s.getString(id + ".이름"))) return id;
        return null;
    }

    /** 가장 많이 경기를 치른 능력 (같으면 최근에 쓴 것) */
    private Ability favorite(String id) {
        migrate(id);
        ConfigurationSection u = data.getConfigurationSection("플레이어." + id + ".능력횟수");
        if (u == null) return null;
        String best = null; int n = 0, last = -1;
        for (String k : u.getKeys(false)) {
            int c = u.getInt(k), r = data.getInt("플레이어." + id + ".능력최근." + k);
            if (c > n || (c == n && r > last)) { best = k; n = c; last = r; }
        }
        return best == null ? null : plugin.abilities().find(best);
    }

    /** 1.2.1: "참가 N / 우승 N / 킬 N / 어시스트 N / 많이 쓴 능력: 이름 (등급 Rank)" */
    public void show(CommandSender to, String name) {
        String id = idOf(name);
        if (id == null) { Msg.send(to, "§7" + name + "의 기록이 없어요."); return; }
        String b = "플레이어." + id + ".";
        Ability fav = favorite(id);
        String favText = fav == null ? "§7없음" : "§b" + org.bukkit.ChatColor.stripColor(fav.name()) + " §f(" + fav.rankText() + "§f)";
        Msg.send(to, "§e" + data.getString(b + "이름") + "§f 기록: 참가 " + data.getInt(b + "참가") + " / 우승 " + data.getInt(b + "우승")
                + " / 킬 " + data.getInt(b + "처치") + " / 어시스트 " + data.getInt(b + "어시스트") + " / 많이 쓴 능력: " + favText);
    }

    public void top(CommandSender to) {
        ConfigurationSection s = data.getConfigurationSection("플레이어");
        if (s == null || s.getKeys(false).isEmpty()) { Msg.send(to, "§7아직 기록이 없어요."); return; }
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

    /** 1.2.1: 킬 순위 (킬 많은 순, 같으면 어시스트 많은 순) 상위 10명 + 내 순위 */
    public void killTop(CommandSender to) {
        ConfigurationSection s = data.getConfigurationSection("플레이어");
        if (s == null || s.getKeys(false).isEmpty()) { Msg.send(to, "§7아직 기록이 없어요."); return; }
        List<String> ids = new ArrayList<>(s.getKeys(false));
        ids.sort((a, b) -> s.getInt(b + ".처치") != s.getInt(a + ".처치")
                ? s.getInt(b + ".처치") - s.getInt(a + ".처치") : s.getInt(b + ".어시스트") - s.getInt(a + ".어시스트"));
        Msg.send(to, "§6=== 킬 순위 ===");
        for (int i = 0; i < Math.min(10, ids.size()); i++) to.sendMessage(killLine(s, ids.get(i), i + 1));
        int me = ids.indexOf(idOf(to.getName()));
        if (me >= 0) to.sendMessage("§a내 순위: " + killLine(s, ids.get(me), me + 1));
        else if (to instanceof org.bukkit.entity.Player) to.sendMessage("§7내 순위: 기록 없음");
    }

    private static String killLine(ConfigurationSection s, String id, int rank) {
        return "§e" + rank + "위 §f" + s.getString(id + ".이름") + " §7— §f킬 " + s.getInt(id + ".처치") + " §7· §f어시스트 " + s.getInt(id + ".어시스트");
    }

    /** 이름으로 찾은 플레이어 기록이 있는지 (정확한 이름 돌려줌, 없으면 null) */
    public String recordName(String name) { String id = idOf(name); return id == null ? null : data.getString("플레이어." + id + ".이름"); }

    /** 기록이 있는 플레이어 이름들 */
    public List<String> names() {
        ConfigurationSection s = data.getConfigurationSection("플레이어");
        List<String> l = new ArrayList<>();
        if (s != null) for (String id : s.getKeys(false)) { String n = s.getString(id + ".이름"); if (n != null) l.add(n); }
        l.sort(String.CASE_INSENSITIVE_ORDER);
        return l;
    }

    /** 1.2.1: 초기화 전 기록.yml 을 backups/기록_날짜시간.yml 로 복사. 돌려준 값 = 백업 파일 이름 (실패하면 null) */
    private String backup() {
        save();
        if (!file.exists()) return "(기록 파일 없음)";
        File dir = new File(plugin.getDataFolder(), "backups");
        dir.mkdirs();
        File to = new File(dir, "기록_" + new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date()) + ".yml");
        for (int i = 2; to.exists(); i++) to = new File(dir, to.getName().replace(".yml", "") + "_" + i + ".yml");
        try { Files.copy(file.toPath(), to.toPath()); return "backups/" + to.getName(); }
        catch (IOException e) { plugin.getLogger().warning("기록 백업 실패: " + e.getMessage()); return null; }
    }

    /** 1.3.1 능력 통계 한 줄: 능력, 판 수(예전 기록 포함), 우승, 우승률(%), 평균 킬 */
    public record AbilityStat(Ability ability, int games, int wins, double rate, double avgKills, int rankGames, double avgRank, int topGames, double avgTop) {}

    /** 1.6.6: 능력 통계 정렬 기준 */
    public enum Sort {
        RATE("우승률"), GAMES("판 수"), KILLS("평균 킬"), RANK("평균 순위"), TOP("평균 상위 %");
        public final String ko;
        Sort(String ko) { this.ko = ko; }
        public Sort next() { return values()[(ordinal() + 1) % values().length]; }
        public static Sort of(String s) {
            if (s == null) return RATE;
            for (Sort x : values()) if (x.name().equalsIgnoreCase(s) || x.ko.replace(" ", "").equals(s.replace(" ", ""))) return x;
            return switch (s.toLowerCase(Locale.ROOT)) { case "winrate", "win", "우승" -> RATE; case "kill", "킬" -> KILLS; case "순위" -> RANK; case "상위", "%" -> TOP; case "판" -> GAMES; default -> null; };
        }
    }

    /** 1.3.1: 능력별 통계. 판 수 = 모든 플레이어의 '능력횟수' 합(예전 기록 포함). 우승·킬은 1.3.1부터 쌓인 값 (평균 킬은 1.3.1 판 수로 나눔). 우승률 높은 순 */
    public List<AbilityStat> abilityStats() {
        Map<String, Integer> games = new HashMap<>();
        ConfigurationSection s = data.getConfigurationSection("플레이어");
        if (s != null) for (String id : s.getKeys(false)) {
            ConfigurationSection u = s.getConfigurationSection(id + ".능력횟수");
            if (u != null) for (String k : u.getKeys(false)) { Ability a = plugin.abilities().find(k); games.merge(a == null ? k : a.id, u.getInt(k), Integer::sum); } // 1.3.2: 옛 id 는 새 id 로 합쳐 셈
        }
        List<AbilityStat> l = new ArrayList<>();
        for (Map.Entry<String, Integer> e : games.entrySet()) {
            Ability a = plugin.abilities().find(e.getKey());
            if (a == null || e.getValue() <= 0) continue;
            String b = "능력통계." + a.id + ".";
            int g = e.getValue(), w = data.getInt(b + "우승"), newG = data.getInt(b + "판");
            int rg = data.getInt(b + "순위판"); // 1.6.4: 평균 순위 (이번 버전부터 쌓임)
            int tg = data.getInt(b + "상위판"); // 1.6.6: 평균 상위 % (이번 버전부터 쌓임)
            int counted = Math.max(0, g - data.getInt(b + "승패없음")); // 1.6.6: 탈락을 끈 판은 우승률에서 뺌
            l.add(new AbilityStat(a, g, w, counted > 0 ? 100.0 * w / counted : 0, newG > 0 ? (double) data.getInt(b + "처치") / newG : 0, rg, rg > 0 ? (double) data.getInt(b + "순위합") / rg : 0,
                    tg, tg > 0 ? data.getDouble(b + "상위합") / tg : 0));
        }
        l.sort((x, y) -> x.rate() != y.rate() ? Double.compare(y.rate(), x.rate()) : Integer.compare(y.games(), x.games()));
        return l;
    }

    /** 1.6.6: 정렬 기준대로. 순위·상위 % 는 낮을수록 위, 기록이 없는 능력은 맨 아래 */
    public List<AbilityStat> abilityStats(Sort sort) {
        List<AbilityStat> l = abilityStats();
        Comparator<AbilityStat> c = switch (sort == null ? Sort.RATE : sort) {
            case RATE -> null;
            case GAMES -> Comparator.comparingInt(AbilityStat::games).reversed();
            case KILLS -> Comparator.comparingDouble(AbilityStat::avgKills).reversed();
            case RANK -> Comparator.<AbilityStat>comparingInt(x -> x.rankGames() > 0 ? 0 : 1).thenComparingDouble(AbilityStat::avgRank);
            case TOP -> Comparator.<AbilityStat>comparingInt(x -> x.topGames() > 0 ? 0 : 1).thenComparingDouble(AbilityStat::avgTop);
        };
        if (c != null) l.sort(c.thenComparing(Comparator.comparingInt(AbilityStat::games).reversed()));
        return l;
    }

    /** /ya stats ability [쪽]: 10개씩 */
    public void showAbilityStats(CommandSender to, int page) { showAbilityStats(to, page, Sort.RATE); }

    public void showAbilityStats(CommandSender to, int page, Sort sort) {
        List<AbilityStat> l = abilityStats(sort);
        if (l.isEmpty()) { Msg.send(to, "§7아직 능력 기록이 없어요."); return; }
        int pages = (l.size() + 9) / 10; page = Math.max(1, Math.min(pages, page));
        Msg.send(to, "§6능력 통계 §7(" + page + "/" + pages + "쪽, " + sort.ko + " 순. 우승·킬은 1.3.1부터 쌓여요)");
        for (int i = (page - 1) * 10; i < Math.min(l.size(), page * 10); i++) {
            AbilityStat a = l.get(i);
            to.sendMessage("§e" + (i + 1) + ". §b" + a.ability().name() + "§7(" + a.ability().rankText() + "§7) §f" + a.games() + "판 · 우승 " + a.wins() + " · 우승률 " + String.format("%.1f", a.rate()) + "% · 평균 킬 " + String.format("%.2f", a.avgKills()) + (a.rankGames() > 0 ? " · 평균 순위 " + String.format("%.1f", a.avgRank()) + "위" : "") + (a.topGames() > 0 ? " · 평균 상위 " + String.format("%.0f", a.avgTop()) + "%" : ""));
        }
        if (page < pages) Msg.send(to, "§7다음 쪽: /ya stats ability " + (page + 1) + (sort == Sort.RATE ? "" : " " + sort.name().toLowerCase(Locale.ROOT)));
    }

    /** 한 사람 기록 지우기 (우승·킬 순위에서도 빠짐). 돌려준 값 = 백업 파일, 기록이 없으면 "" */
    public String resetPlayer(String name) {
        String id = idOf(name);
        if (id == null) return "";
        String b = backup();
        if (b == null) return null;
        data.set("플레이어." + id, null);
        save();
        return b;
    }

    /** 모든 기록(플레이어 기록·경기 기록) 지우기. 돌려준 값 = 백업 파일 */
    public String resetAll() {
        String b = backup();
        if (b == null) return null;
        data = new YamlConfiguration();
        save();
        return b;
    }

    private void save() {
        try { data.save(file); } catch (IOException ignored) {}
    }
}
