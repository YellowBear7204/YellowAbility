package kr.yellowbear.yellowability;

import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.function.Consumer;

/**
 * 경기장(자기장) 관리.
 * - 경기장: 명령어로 정한 값(중심+한 변)이 있으면 그것, 없으면 스폰 주변 건축물 자동 탐색, 그래도 없으면 기본 크기.
 * - 최종 구역: 기본은 월드 스폰, 명령어로 서 있는 곳 지정. 크기는 설정값(기본 30, /ya final size).
 * 마인크래프트 월드보더는 정사각형만 지원합니다.
 */
public class ArenaManager {
    private final YellowAbility plugin;
    private final File file;
    private final YamlConfiguration data;

    // 이번 경기에 쓰는 값
    private Location center;
    private double size;
    private final List<BukkitTask> tasks = new ArrayList<>();
    private boolean finalStarted;
    private Location finalAt;

    // 경기 전 월드보더 (복원용)
    private Location oldCenter;
    private double oldSize, oldDamage, oldBuffer;
    private int oldWarn;
    private World borderWorld;
    /** 이번 경기 다각형 (없으면 null) */
    private List<double[]> poly;
    private BukkitTask zoneTask;
    private final Map<java.util.UUID, String> shown = new HashMap<>();
    private final Map<java.util.UUID, Integer> outCount = new HashMap<>();

    public ArenaManager(YellowAbility plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "경기장.yml");
        data = YamlConfiguration.loadConfiguration(file);
        savesFile = new File(plugin.getDataFolder(), "경기장목록.yml");
        saves = YamlConfiguration.loadConfiguration(savesFile);
    }

    // ---------- 저장한 경기장 (경기장목록.yml, 서버를 껐다 켜도 남음) ----------
    private final File savesFile;
    private final YamlConfiguration saves;

    /** 지금 쓰는(불러온) 경기장 이름, 없으면 null */
    public String current() { return data.getString("경기장.이름", null); }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> savedRaw() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<?, ?> m : saves.getMapList("목록")) out.add(new java.util.LinkedHashMap<>((Map<String, Object>) m));
        return out;
    }

    public List<String> savedNames() { List<String> l = new ArrayList<>(); for (Map<String, Object> m : savedRaw()) l.add(String.valueOf(m.get("이름"))); return l; }

    @SuppressWarnings("unchecked")
    public List<String> savedVertices(String name) {
        for (Map<String, Object> m : savedRaw()) if (name.equals(String.valueOf(m.get("이름")))) return new ArrayList<>((List<String>) m.get("꼭짓점"));
        return null;
    }

    /** 모양: 정사각형 / 직사각형 / 다각형 */
    public static String shape(List<String> v) {
        if (v.size() == 2) { List<double[]> d = parse(v); return rect(d) == null ? "정사각형" : "직사각형"; }
        return "다각형";
    }

    /** 지금 꼭짓점을 이름으로 저장. 0 = 저장, 1 = 같은 이름 있음(force 아님), 2 = 저장할 꼭짓점 없음 */
    public int saveArena(String name, boolean force) {
        List<String> v = vertexList();
        if (v.size() != 2 && (v.size() < 4 || polygon(Bukkit.getWorld(v.get(0).split(";")[0])) == null)) return 2;
        List<Map<String, Object>> list = savedRaw();
        int at = -1; for (int i = 0; i < list.size(); i++) if (name.equals(String.valueOf(list.get(i).get("이름")))) at = i;
        if (at >= 0 && !force) return 1;
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("이름", name); m.put("월드", v.get(0).split(";")[0]); m.put("꼭짓점", new ArrayList<>(v));
        if (at >= 0) list.set(at, m); else list.add(m);
        saves.set("목록", list); saveSaves();
        data.set("경기장.이름", name); save();
        return 0;
    }

    /** 저장한 경기장을 지금 경기장으로. 실패하면 안내 글, 되면 null */
    public String loadArena(String name) {
        List<String> v = savedVertices(name);
        if (v == null) return "§c'" + name + "' 이라는 저장한 경기장이 없어요. §f/ya arena list";
        World w = Bukkit.getWorld(v.get(0).split(";")[0]);
        if (w == null) return "§c그 경기장의 월드(" + v.get(0).split(";")[0] + ")가 없어요.";
        data.set("경기장", null);
        data.set("경기장.꼭짓점", v); save();
        applyShape(w);
        data.set("경기장.이름", name); save();
        return null;
    }

    public boolean deleteArena(String name) {
        List<Map<String, Object>> list = savedRaw();
        boolean gone = list.removeIf(m -> name.equals(String.valueOf(m.get("이름"))));
        if (!gone) return false;
        saves.set("목록", list); saveSaves();
        if (name.equals(current())) { data.set("경기장.이름", null); save(); }
        return true;
    }

    private void saveSaves() {
        try { saves.save(savesFile); } catch (IOException e) { plugin.getLogger().warning("경기장목록.yml 저장 실패: " + e.getMessage()); }
    }

    /** 1.6.6: 지금 경기장이 있는 월드 (꼭짓점·저장한 경기장, 아니면 직접 정한 중심). 정한 것이 없으면 null */
    public World arenaWorld() {
        List<String> v = vertexList();
        if (!v.isEmpty()) { World w = Bukkit.getWorld(v.get(0).split(";")[0]); if (w != null) return w; }
        if (data.getDouble("경기장.크기", 0) > 0) { Location c = loadLoc("경기장.중심"); if (c != null) return c.getWorld(); }
        return null;
    }

    public Location center() { return center; }
    public double size() { return size; }
    public boolean finalStarted() { return finalStarted; }

    // ---------- 명령어로 정하는 값 ----------
    public void setCenter(Location l) { saveLoc("경기장.중심", l); save(); }
    /** 직접 정한 한 변 (없으면 기본 크기) */
    public int wantedSize() { return (int) data.getDouble("경기장.크기", plugin.getConfig().getInt("경기장.기본크기", 300)); }
    public void setSize(double s) { data.set("경기장.크기", s); save(); }
    public void setCorner(int n, Location l) { saveLoc("경기장.모서리" + n, l); save(); }
    public void resetManual() { data.set("경기장", null); save(); }
    public void setFinal(Location l) { saveLoc("최종장소", l); save(); }
    public void resetFinal() { data.set("최종장소", null); save(); }

    // ---------- 꼭짓점 (pos1, pos2, pos3 ...) ----------
    public List<String> vertexList() { return data.getStringList("경기장.꼭짓점"); }

    /** 저장한 꼭짓점 {x, z}. 다른 월드면 null */
    public List<double[]> vertices(World w) {
        List<double[]> r = new ArrayList<>();
        for (String s : vertexList()) {
            String[] v = s.split(";");
            if (v.length < 3 || w != null && !v[0].equals(w.getName())) return null;
            r.add(new double[]{Double.parseDouble(v[1]), Double.parseDouble(v[2])});
        }
        return r;
    }

    /** 쓸 수 있는 다각형 (4개 이상, 가로·세로 변만) */
    public List<double[]> polygon(World w) {
        List<double[]> v = vertices(w);
        if (v != null && v.size() == 2) return rect(v); // pos1·pos2 가 정사각형이 아닌 직사각형이면 직접 만든 자기장
        return v != null && v.size() >= 4 && Zone.check(v) == null ? v : null;
    }

    /** 두 점이 정사각형이 아닌 직사각형이면 네 꼭짓점, 정사각형(또는 한 줄)이면 null (진짜 월드보더) */
    static List<double[]> rect(List<double[]> v) {
        double[] a = v.get(0), b = v.get(1);
        double dx = Math.abs(a[0] - b[0]), dz = Math.abs(a[1] - b[1]);
        if (dx == 0 || dz == 0 || dx == dz) return null;
        return new ArrayList<>(List.of(new double[]{a[0], a[1]}, new double[]{b[0], a[1]}, new double[]{b[0], b[1]}, new double[]{a[0], b[1]}));
    }

    /** n 번 꼭짓점을 서 있는 곳으로. 돌려주는 글을 그대로 보여 주면 됨 */
    public String setVertex(int n, Location l) {
        List<String> list = new ArrayList<>(vertexList());
        if (n < 1 || n > list.size() + 1) return "§c지금은 pos1 ~ pos" + (list.size() + 1) + " 를 찍을 수 있어요. (번호 순서대로 이어져요)";
        if (!list.isEmpty() && !list.get(0).startsWith(l.getWorld().getName() + ";")) return "§c다른 월드에 찍은 꼭짓점이 있어요. /ya arena pos clear 로 지운 뒤 찍어 주세요.";
        double x = l.getBlockX() + 0.5, z = l.getBlockZ() + 0.5;
        String entry = l.getWorld().getName() + ";" + x + ";" + z + ";" + l.getBlockY();
        List<String> next = new ArrayList<>(list);
        if (n == list.size() + 1) next.add(entry); else next.set(n - 1, entry);
        if (next.size() >= 3) { // 다각형으로 이어 갈 때는 앞뒤 점과 가로·세로로만
            List<double[]> v = parse(next);
            for (int k : new int[]{n - 2, n - 1}) {
                if (k < 0 || k + 1 >= v.size()) continue;
                double[] a = v.get(k), b = v.get(k + 1);
                if (a[0] != b[0] && a[1] != b[1]) return "§c" + (k + 1) + "번과 " + (k + 2) + "번이 대각선이에요. 다각형은 가로·세로 변만 돼요. §7(이어지는 두 점은 X 나 Z 가 같아야 해요)";
                if (a[0] == b[0] && a[1] == b[1]) return "§c" + (k + 1) + "번과 " + (k + 2) + "번이 같은 자리예요.";
            }
        }
        data.set("경기장.꼭짓점", next); data.set("경기장.이름", null); save();
        return "§a꼭짓점 " + n + " 저장 §7(X " + l.getBlockX() + " Z " + l.getBlockZ() + ")§a. " + applyShape(l.getWorld());
    }

    public String removeVertex(int n) {
        List<String> list = new ArrayList<>(vertexList());
        if (n < 1 || n > list.size()) return "§c1 ~ " + list.size() + " 번호를 넣어 주세요.";
        list.remove(n - 1);
        data.set("경기장.꼭짓점", list); data.set("경기장.이름", null); save();
        World w = list.isEmpty() ? null : Bukkit.getWorld(list.get(0).split(";")[0]);
        return "§a꼭짓점 " + n + "번을 지웠어요. 뒤 번호는 하나씩 당겨져요. " + (w == null ? "" : applyShape(w));
    }

    public void clearVertices() { data.set("경기장.꼭짓점", null); data.set("경기장.이름", null); save(); }

    /** 꼭짓점 수에 따라 경기장을 정하고 설명을 돌려줌 */
    private String applyShape(World w) {
        List<double[]> v = vertices(w);
        if (v == null || v.isEmpty()) return "";
        if (v.size() == 1) return "§7pos2 를 찍으면 사각형, pos4 까지 이어서 찍으면 다각형이 돼요.";
        if (v.size() == 2) { applyCorners(); return rect(v) != null ? "§a두 점으로 직사각형 경기장을 정했어요 §7(직접 만든 자기장, 서서히 줄면서 정사각형이 돼요)§a: §f" + describe(w).split("\n")[0] : "§a두 점으로 정사각형 경기장을 정했어요 §7(마크 월드보더)§a: §f" + describe(w).split("\n")[0]; }
        if (v.size() == 3) return "§e다각형은 꼭짓점이 4개 이상이어야 해요. pos4 를 찍어 주세요.";
        String bad = Zone.check(v);
        if (bad != null) return "§e아직 다각형이 아니에요: " + bad;
        double[] bx = Zone.box(v);
        setCenter(new Location(w, (bx[0] + bx[2]) / 2, w.getSpawnLocation().getY(), (bx[1] + bx[3]) / 2));
        setSize(Math.ceil(Math.max(bx[2] - bx[0], bx[3] - bx[1]) + 2));
        return "§a꼭짓점 " + v.size() + "개로 다각형 경기장을 정했어요. §7(넓이 약 " + (int) Math.abs(Zone.area(v)) + "칸)";
    }

    private static List<double[]> parse(List<String> list) {
        List<double[]> r = new ArrayList<>();
        for (String s : list) { String[] v = s.split(";"); r.add(new double[]{Double.parseDouble(v[1]), Double.parseDouble(v[2])}); }
        return r;
    }

    /** 두 점이 찍혀 있으면 그 사각형으로 중심·크기 계산해 저장 */
    public boolean applyCorners() {
        List<String> vl = vertexList();
        Location a = loadLoc("경기장.모서리1"), b = loadLoc("경기장.모서리2");
        if (vl.size() == 2) { String[] x = vl.get(0).split(";"), y = vl.get(1).split(";"); World vw = Bukkit.getWorld(x[0]);
            if (vw != null) { a = new Location(vw, Double.parseDouble(x[1]), Double.parseDouble(x[3]), Double.parseDouble(x[2])); b = new Location(vw, Double.parseDouble(y[1]), Double.parseDouble(y[3]), Double.parseDouble(y[2])); } }
        if (a == null || b == null || a.getWorld() != b.getWorld()) return false;
        double cx = (a.getX() + b.getX()) / 2, cz = (a.getZ() + b.getZ()) / 2;
        double side = Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getZ() - b.getZ())) + 2;
        setCenter(new Location(a.getWorld(), cx, a.getY(), cz));
        setSize(Math.ceil(side));
        return true;
    }

    /** 최종 장소: /ya final 로 정한 곳, 안 정했으면 /ya arena center 로 정한 곳, 그것도 없으면 월드 스폰 */
    public Location finalLocation(World w) {
        Location l = loadLoc("최종장소");
        if (l != null && l.getWorld() == w) return l;
        Location c = loadLoc("경기장.중심");
        if (c != null && c.getWorld() == w) return c;
        return safeSpawn(w);
    }

    /** 최종 장소를 무엇으로 정했는지 (안내용) */
    public String baseText(World w) { Location f = finalLocation(w); return finalSource(w) + " (X " + f.getBlockX() + " Z " + f.getBlockZ() + ")"; }

    public String finalSource(World w) {
        Location l = loadLoc("최종장소");
        if (l != null && l.getWorld() == w) return "직접 정한 최종 장소";
        Location c = loadLoc("경기장.중심");
        return c != null && c.getWorld() == w ? "경기장 중심(/ya arena center)" : "월드 스폰";
    }

    /** 월드 스폰. 스폰 좌표가 땅속·벽 안이면(옛 맵에 흔함) 그 자리의 맨 위로 */
    public static Location safeSpawn(World w) {
        Location ex = exactSpawn(w);
        if (ex != null) return ex;
        Location l = w.getSpawnLocation();
        l.setX(l.getBlockX() + 0.5); l.setZ(l.getBlockZ() + 0.5);
        var feet = l.getBlock();
        if (!feet.isPassable() || !feet.getRelative(0, 1, 0).isPassable())
            l.setY(w.getHighestBlockYAt(l.getBlockX(), l.getBlockZ()) + 1);
        return l;
    }

    /** /ya setspawn 으로 정한 정확한 스폰 (그 월드일 때만, 방향 없음) */
    public static Location exactSpawn(World w) {
        String v = org.bukkit.plugin.java.JavaPlugin.getPlugin(YellowAbility.class).getConfig().getString("스폰위치", "");
        String[] a = v == null ? new String[0] : v.split(";");
        if (w == null || a.length != 4 || !a[0].equals(w.getName())) return null;
        try { return new Location(w, Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3])); } catch (NumberFormatException x) { return null; }
    }

    /** 스폰 좌표에 그 사람이 보던 방향 그대로 */
    public static Location facing(Location to, org.bukkit.entity.Player p) { Location l = to.clone(); l.setYaw(p.getLocation().getYaw()); l.setPitch(p.getLocation().getPitch()); return l; }

    public String describe(World w) {
        Location c = loadLoc("경기장.중심");
        double s = data.getDouble("경기장.크기", 0);
        String arena = (c != null && s > 0)
                ? "직접 지정: 중심 " + fmt(c) + ", 한 변 " + (int) s
                : (s > 0 ? "직접 지정: 스폰 중심, 한 변 " + (int) s : "자동 (시작할 때 스폰 주변 건축물 탐색)");
        List<String> vl = vertexList();
        if (vl.size() == 2) { List<double[]> v = vertices(null); List<double[]> r = v == null ? null : rect(v); if (r != null) arena = "직접 지정: 직사각형 " + (int) Math.abs(r.get(0)[0] - r.get(2)[0]) + "×" + (int) Math.abs(r.get(0)[1] - r.get(2)[1]) + " (직접 만든 자기장)"; }
        if (vl.size() >= 4) { List<double[]> v = vertices(null); String bad = v == null ? "다른 월드" : Zone.check(v); arena = bad == null ? "직접 지정: 다각형 (꼭짓점 " + vl.size() + "개, 넓이 약 " + (int) Math.abs(Zone.area(v)) + "칸)" : arena + " §c(꼭짓점 " + vl.size() + "개는 아직 다각형이 아님: " + bad + ")"; }
        return "§f경기장: §e" + arena + "\n§f최종 구역(자기장 기준): §e" + finalSource(w) + " " + fmt(finalLocation(w))
                + " §7(한 변 " + plugin.getConfig().getInt("최종구역.크기", 40) + " 고정)";
    }

    // ---------- 경기 준비 ----------
    /** 경기장 결정 후 done(설명문) 호출 */
    public void prepare(World w, Consumer<String> done) {
        finalStarted = false; reachedFinal = false; shrinkBegan = false;
        finalAt = null;
        poly = polygon(w);
        polyLocked = false; polyTarget = null; sqTarget = null;
        if (poly != null) { // 다각형: 다각형을 덮는 정사각형에서 시작해 최종 장소(최종 구역이 다각형 안에 다 들어가는 가장 가까운 곳) 쪽으로 줄어듦
            Location f = finalLocation(w);
            double[] bx = Zone.box(poly);
            polyTarget = finalSquare(poly, f.getX(), f.getZ(), plugin.getConfig().getInt("최종구역.크기", 40) / 2.0);
            double cx = (bx[0] + bx[2]) / 2, cz = (bx[1] + bx[3]) / 2;
            center = new Location(w, cx, w.getHighestBlockYAt((int) Math.floor(cx), (int) Math.floor(cz)) + 1, cz);
            size = Math.ceil(Math.max(bx[2] - bx[0], bx[3] - bx[1]) + 2);
            done.accept(vertexList().size() == 2 ? "직접 정한 직사각형 경기장 (pos1·pos2)" : "직접 정한 다각형 경기장 (꼭짓점 " + poly.size() + "개)");
            return;
        }
        Location c = loadLoc("경기장.중심");
        double s = data.getDouble("경기장.크기", 0);
        if (s > 0) {
            center = (c != null && c.getWorld() == w) ? c : safeSpawn(w);
            size = s;
            done.accept("직접 지정한 경기장 (한 변 " + (int) s + ")");
            return;
        }
        plugin.getLogger().info("맵을 살펴보며 경기장 범위를 찾는 중..."); // 1.1.1: 시작 안내 순서에 맞춰 채팅에는 안 보냄
        int gen = ++prepGen; // 1.6.3: 멈추고 바로 다시 시작해도 앞 판 탐색 결과가 새 판 경기장을 덮지 않게
        autoDetect(w, found -> {
            if (gen != prepGen) return;
            if (found != null) {
                center = found.getKey(); size = found.getValue();
                done.accept("건축물 구역 자동 탐색 (한 변 " + (int) size + ")");
            } else {
                center = safeSpawn(w);
                size = plugin.getConfig().getDouble("경기장.기본크기", 300);
                done.accept("건축물을 찾지 못해 기본 크기 (한 변 " + (int) size + "), /ya arena size 로 바꿀 수 있어요");
            }
        }, gen);
    }

    /** 스폰 주변 청크를 훑어 사람이 지은 블록이 모인 구역을 찾음. 몇 초에 나눠 처리해서 서버 렉을 줄임 */
    private int prepGen;
    public void autoDetect(World w, Consumer<Map.Entry<Location, Double>> done) { autoDetect(w, done, null); }
    private void autoDetect(World w, Consumer<Map.Entry<Location, Double>> done, Integer gen) {
        int radius = plugin.getConfig().getInt("경기장.자동탐색반경", 480) >> 4;
        Location sp = w.getSpawnLocation();
        int scx = sp.getBlockX() >> 4, scz = sp.getBlockZ() >> 4;
        List<int[]> todo = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++)
            for (int dz = -radius; dz <= radius; dz++) todo.add(new int[]{scx + dx, scz + dz});
        Set<Long> built = new HashSet<>();
        Map<String, byte[]> regions = new HashMap<>();
        new BukkitRunnable() {
            int i = 0;
            @Override public void run() {
                if (gen != null && gen != prepGen) { cancel(); return; }
                long until = System.nanoTime() + 25_000_000L; // 틱당 최대 25ms
                while (i < todo.size() && System.nanoTime() < until) {
                    int[] c = todo.get(i++);
                    if (!w.isChunkLoaded(c[0], c[1]) && !savedOnDisk(w, c[0], c[1], regions)) continue;
                    if (BuiltBlocks.chunkScore(w.getChunkAt(c[0], c[1]).getChunkSnapshot(true, false, false), w.getMinHeight()) >= 3)
                        built.add(key(c[0], c[1]));
                }
                if (i < todo.size()) return;
                cancel();
                done.accept(cluster(w, built, scx, scz));
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    /**
     * 월드 폴더의 지역 파일(.mca) 머리표로 저장된 청크인지 확인.
     * 옛 버전 맵의 아직 변환 안 된 청크는 isChunkGenerated 가 false 라서 이렇게 봐야 도시 전체를 찾을 수 있음
     */
    private static boolean savedOnDisk(World w, int cx, int cz, Map<String, byte[]> regions) {
        String name = "r." + (cx >> 5) + "." + (cz >> 5) + ".mca";
        byte[] head = regions.computeIfAbsent(name, n -> {
            String dim = w.getEnvironment() == World.Environment.NETHER ? "DIM-1/region"
                    : w.getEnvironment() == World.Environment.THE_END ? "DIM1/region" : "region";
            File f = new File(new File(w.getWorldFolder(), dim), n);
            if (!f.isFile()) return new byte[0];
            try (var in = new java.io.FileInputStream(f)) { return in.readNBytes(4096); } catch (IOException e) { return new byte[0]; }
        });
        int i = ((cx & 31) + (cz & 31) * 32) * 4;
        return head.length >= i + 4 && (head[i] | head[i + 1] | head[i + 2] | head[i + 3]) != 0;
    }

    private Map.Entry<Location, Double> cluster(World w, Set<Long> built, int scx, int scz) {
        if (built.isEmpty()) return null;
        // 스폰에서 가장 가까운 건축 청크부터 시작해 1칸 틈까지 이어진 덩어리를 찾음
        long start = built.stream().min(Comparator.comparingDouble(k -> {
            int x = (int) (k >> 32), z = (int) (long) k; return Math.hypot(x - scx, z - scz);
        })).orElseThrow();
        Set<Long> seen = new HashSet<>(); Deque<Long> q = new ArrayDeque<>();
        q.add(start); seen.add(start);
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        while (!q.isEmpty()) {
            long k = q.poll(); int x = (int) (k >> 32), z = (int) k;
            minX = Math.min(minX, x); maxX = Math.max(maxX, x); minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                long n = key(x + dx, z + dz);
                if (built.contains(n) && seen.add(n)) q.add(n);
            }
        }
        if (seen.size() < 2) return null;
        double margin = plugin.getConfig().getDouble("경기장.자동여백", 16);
        double x1 = minX * 16, x2 = maxX * 16 + 16, z1 = minZ * 16, z2 = maxZ * 16 + 16;
        double side = Math.max(x2 - x1, z2 - z1) + margin * 2;
        double cx = (x1 + x2) / 2, cz = (z1 + z2) / 2;
        return Map.entry(new Location(w, cx, w.getHighestBlockYAt((int) cx, (int) cz) + 1, cz), side);
    }

    private static long key(int x, int z) { return ((long) x << 32) | (z & 0xffffffffL); }

    // ---------- 자기장 ----------
    public void startBorder(World w) {
        WorldBorder b = w.getWorldBorder();
        borderWorld = w;
        plugin.guard().putBorder(w);
        oldCenter = b.getCenter(); oldSize = b.getSize(); oldDamage = b.getDamageAmount();
        oldBuffer = b.getDamageBuffer(); oldWarn = b.getWarningDistance();
        b.setCenter(center);
        b.setSize(size);
        b.setDamageAmount(0); // 피해·밀기는 tick() 이 직접 (다각형과 같은 방식)
        if (zoneTask != null) zoneTask.cancel();
        zoneTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L); // 매 틱: 밖으로 넘어가면 바로 안으로. 피해·밀기·유리 벽은 0.5초마다
        b.setDamageBuffer(0);
        b.setWarningDistance(5);
    }

    /** 전투 시작부터 단계별 축소 예약 */
    public void scheduleShrink() {
        final double fin = plugin.getConfig().getInt("최종구역.크기", 40);
        // 단계 목록: {대기(초), 목표 크기, 축소시간(초)}. 자기장 레벨을 쓰면 레벨 수만큼 나눠 마지막은 최종 구역 크기
        List<double[]> plan = new ArrayList<>();
        boolean levels = levelOn();
        if (levels) {
            int n = level();
            long w0 = stageWait(), shrinkEach = stageShrink(); // 실제 대기·축소는 단계가 시작될 때 다시 읽음
            for (int i = 1; i <= n; i++) plan.add(new double[]{w0, i == n ? fin : size - (size - fin) * i / n, shrinkEach});
        } else for (Map<?, ?> ph : plugin.getConfig().getMapList("경기장.축소단계"))
            plan.add(new double[]{num(ph.get("대기"), 300).doubleValue(), num(ph.get("비율"), 0.5).doubleValue() * size, num(ph.get("축소시간"), 60).doubleValue()});
        if (levels && size <= fin) plan.clear(); // 처음부터 최종 크기 이하면 줄일 게 없음
        // 줄어드는 동안 중심을 최종 장소 쪽으로: 크기 s 일 때 중심 = 최종 + (처음 중심 - 최종) × (s - 마지막 크기) / (처음 크기 - 마지막 크기). 최종 장소는 늘 안쪽
        double last = size;
        for (double[] ph : plan) last = Math.min(last, Math.max(levels ? fin : 10, ph[1]));

        Location f = finalLocation(borderWorld);
        for (var op : Bukkit.getOnlinePlayers()) if (op.isOp()) Msg.send(op, "§7자기장 기준: §f" + finalSource(borderWorld) + " §7(X " + f.getBlockX() + " Z " + f.getBlockZ() + ")");
        double h = size / 2 - 1;
        double tx = Zone.clamp(f.getX(), center.getX() - h, center.getX() + h), tz = Zone.clamp(f.getZ(), center.getZ() - h, center.getZ() + h);
        final boolean polyMode = poly != null;
        if (polyMode) { tx = polyTarget[0]; tz = polyTarget[1]; last = Math.max(last, fin); // 직접 만든 자기장: 최종 구역 크기에서 멈추고 월드보더로
            if (Math.abs(tx - f.getX()) > 0.01 || Math.abs(tz - f.getZ()) > 0.01) for (var op : Bukkit.getOnlinePlayers()) if (op.isOp()) Msg.send(op, "§e최종 장소 둘레가 경기장 밖으로 나가서, 최종 구역이 경기장 안에 다 들어가는 가장 가까운 곳(X " + (int) Math.floor(tx) + " Z " + (int) Math.floor(tz) + ")을 향해 줄어들어요."); }
        else if (tx != f.getX() || tz != f.getZ()) for (var op : Bukkit.getOnlinePlayers()) if (op.isOp()) Msg.send(op, "§e최종 장소가 경기장 밖이라, 경기장 안 가장 가까운 곳(X " + (int) tx + " Z " + (int) tz + ")을 향해 줄어들어요.");
        sqTarget = polyMode ? null : new double[]{tx, tz};
        final double endSize = last;
        final double fx = tx, fz = tz, sx = center.getX(), sz = center.getZ(), s0 = size;
        final int total = plan.size();
        // 1.2.0: 단계를 하나씩 이어서 예약 → 게임 중에 대기·축소 시간을 바꾸면 다음 단계부터 적용 (레벨 모드는 그때의 config 값, 축소단계 목록은 목록 값)
        java.util.function.IntConsumer[] stage = new java.util.function.IntConsumer[1];
        stage[0] = idx -> {
            if (finalStarted || borderWorld == null || idx >= total) return;
            double[] ph = plan.get(idx);
            final int no = idx + 1;
            final boolean lastStage = no == total;
            final long wait = levels ? stageWait() : (long) ph[0];
            final double goal = ph[1];
            final long shrink = levels ? stageShrink() : (long) ph[2];
            setBarStage(no, total, levels, wait, shrink);
            if (levels) Msg.all("§e자기장 " + no + "/" + total + "단계: §f" + wait + "초 뒤 줄어듭니다." + (lastStage ? " §7(마지막: 최종 구역 크기 " + (int) fin + "까지)" : ""));
            if (wait > 30) tasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!finalStarted) Msg.all("§e30초 뒤 자기장이 줄어듭니다.");
            }, (wait - 30) * 20L));
            tasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (finalStarted || borderWorld == null) return;
                shrinkBegan = true;
                Msg.all("§c자기장이 줄어들기 시작합니다! §7(" + (levels ? no + "/" + total + "단계, " : "") + shrink + "초 동안)");
                for (var p : Bukkit.getOnlinePlayers()) p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.6f);
                WorldBorder wb = borderWorld.getWorldBorder();
                if (polyLocked) return; // 이미 최종 구역 크기 월드보더
                double from = wb.getSize(), to = levels ? (lastStage ? fin : Math.max(fin, goal)) : Math.max(polyMode ? fin : 10, goal);
                long steps = Math.max(1, shrink * 4); // 0.25초마다 크기와 중심을 조금씩
                final long[] n = {0};
                BukkitTask[] me = new BukkitTask[1];
                me[0] = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
                    if (finalStarted || borderWorld == null) { me[0].cancel(); return; }
                    n[0]++;
                    double s = from + (to - from) * Math.min(1, n[0] / (double) steps);
                    double k = s0 - endSize <= 0 ? 0 : Math.max(0, Math.min(1, (s - endSize) / (s0 - endSize)));
                    wb.setCenter(fx + (sx - fx) * k, fz + (sz - fz) * k);
                    wb.setSize(s);
                    if (levels && lastStage && n[0] >= steps) reachedFinal = true; // 마지막 단계: 최종 구역 크기까지 다 줄어듦
                    if (polyMode && s <= fin + 1e-6) { lockPoly(); me[0].cancel(); return; }
                    if (n[0] >= steps) me[0].cancel();
                }, 0L, 5L);
                tasks.add(me[0]);
            }, wait * 20L));
            tasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> stage[0].accept(idx + 1), (wait + shrink) * 20L)); // 다음 단계
        };
        startBar();
        if (total > 0) tasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> stage[0].accept(0), 1L));
    }

    /** 1.2.0: 단계마다 줄어들기 전 대기 시간(초). 예전 config 에 대기합계만 있으면 대기합계 ÷ 레벨 */
    public long stageWait() {
        var c = plugin.getConfig();
        long v = c.contains("자기장레벨.단계대기", true) ? c.getLong("자기장레벨.단계대기")
                : c.contains("자기장레벨.대기합계", true) ? Math.round(c.getLong("자기장레벨.대기합계") / (double) level()) : c.getLong("자기장레벨.단계대기", 240);
        return clampTime(v);
    }
    /** 1.2.0: 단계마다 줄어드는 시간(초) */
    public long stageShrink() { return clampTime(plugin.getConfig().getLong("자기장레벨.축소시간", 60)); }
    public static final long TIME_MIN = 10, TIME_MAX = 3600;
    public static long clampTime(long v) { return Math.max(TIME_MIN, Math.min(TIME_MAX, v)); }

    /** 자기장 레벨 (줄어드는 횟수) 기능 */
    /** 1.0.2: 자기장 자체 켜기/끄기 (config 자기장사용). 끄면 경기장 벽·축소·최종 장소 모으기가 모두 없음. 다음 게임부터 */
    public boolean zoneOn() { return plugin.getConfig().getBoolean("자기장사용", true); }
    /** 이번 게임에 자기장이 켜져 있는지 */
    public boolean active() { return borderWorld != null; }
    public boolean levelOn() { return plugin.getConfig().getBoolean("자기장레벨.사용", true); }
    public int level() { return Math.max(1, Math.min(10, plugin.getConfig().getInt("자기장레벨.레벨", 3))); }
    /** 마지막 단계가 끝나 최종 구역 크기까지 다 줄었는지 */
    private boolean reachedFinal;
    public boolean reachedFinal() { return reachedFinal; }

    /** 최종 구역: 고정 크기 */
    private boolean polyLocked;
    /** 1.6.2: 네모 자기장이 줄어드는 목표 (최종 장소를 경기장 안으로 당긴 곳) */
    private double[] sqTarget;
    private double[] polyTarget;

    /** 최종 구역(한 변 2h)이 다각형 안에 다 들어가는, 최종 장소에서 가장 가까운 중심 */
    static double[] finalSquare(List<double[]> v, double fx, double fz, double h) {
        if (squareIn(v, fx, fz, h)) return new double[]{fx, fz};
        double[] q = Zone.pull(v, fx, fz, h);
        if (q != null && squareIn(v, q[0], q[1], h)) return q;
        double[] bx = Zone.box(v); double[] best = null; double bd = Double.MAX_VALUE;
        for (double x = bx[0] + h; x <= bx[2] - h; x += 0.5) for (double z = bx[1] + h; z <= bx[3] - h; z += 0.5) {
            double d = (x - fx) * (x - fx) + (z - fz) * (z - fz);
            if (d < bd && squareIn(v, x, z, h)) { bd = d; best = new double[]{x, z}; }
        }
        if (best != null) return best;
        q = Zone.pull(v, fx, fz, 2); // 다각형이 최종 구역보다 좁으면 안쪽 가장 가까운 곳
        return q != null ? q : new double[]{(bx[0] + bx[2]) / 2, (bx[1] + bx[3]) / 2};
    }

    private static boolean squareIn(List<double[]> v, double cx, double cz, double h) {
        for (double t = -h; t <= h; t += 0.5)
            if (!Zone.inside(v, cx + t, cz - h) || !Zone.inside(v, cx + t, cz + h) || !Zone.inside(v, cx - h, cz + t) || !Zone.inside(v, cx + h, cz + t)) return false;
        return Zone.inside(v, cx, cz);
    }

    /** 직접 만든 자기장이 최종 구역 크기가 되면: 유리 벽을 지우고 같은 중심·크기의 진짜 월드보더로 */
    private void lockPoly() {
        if (poly == null || polyLocked) return;
        polyLocked = true;
        clearGlass();
        poly = null;
        Msg.all("§e자기장이 최종 구역 크기가 되어 진짜 자기장(월드보더)으로 바뀌었어요.");
    }

    /** 최종 장소로 모일 곳: 이미 월드보더로 바뀌었으면 그 중심 */
    public Location finalPoint(World w) {
        Location f = finalLocation(w);
        if (!polyLocked || borderWorld != w) {
            // 1.6.2: 최종 장소가 경기장 밖이면 자기장이 줄어든 곳(경기장 안 가장 가까운 곳)으로 모음
            if (!polyLocked && sqTarget != null && borderWorld == w && (Math.abs(sqTarget[0] - f.getX()) > 0.01 || Math.abs(sqTarget[1] - f.getZ()) > 0.01))
                return new Location(w, sqTarget[0], w.getHighestBlockYAt((int) Math.floor(sqTarget[0]), (int) Math.floor(sqTarget[1])) + 1, sqTarget[1], f.getYaw(), f.getPitch());
            return f;
        }
        WorldBorder b = w.getWorldBorder();
        double x = b.getCenter().getX(), z = b.getCenter().getZ();
        return new Location(w, x, w.getHighestBlockYAt((int) Math.floor(x), (int) Math.floor(z)) + 1, z, f.getYaw(), f.getPitch());
    }

    public void startFinal(Location at) {
        finalStarted = true;
        finalAt = at;
        cancelTasks();
        clearGlass(); // 최종 장소부터는 진짜 월드보더만
        WorldBorder b = borderWorld.getWorldBorder();
        b.setCenter(at);
        b.setSize(plugin.getConfig().getInt("최종구역.크기", 40));
    }

    /** 1.0.1: 이번 경기에서 자기장이 한 번이라도 줄어들기 시작했는지 (탈락 끔 부활 위치용) */
    private boolean shrinkBegan;
    public boolean shrunk() { return borderWorld != null && (shrinkBegan || finalStarted); }

    /** 지금 자기장 정사각형 {중심 x, 중심 z, 반 변}. 게임 중이 아니면 null */
    public double[] liveBox() {
        if (borderWorld == null) return null;
        WorldBorder b = borderWorld.getWorldBorder();
        return new double[]{b.getCenter().getX(), b.getCenter().getZ(), Math.min(b.getSize() / 2, FAR)};
    }

    /** 지금 자기장(다각형 포함) 안쪽이고 경계에서 margin 칸 이상 떨어졌는지 */
    public boolean insideNow(double x, double z, double margin) {
        if (borderWorld == null) return false;
        if (!finalStarted && !inZone(x, z)) return false;
        return edge(x, z) > margin;
    }

    /** 이번 경기 경기장(시작 크기, 다각형이면 다각형 안)인지 */
    public boolean inZone(double x, double z) {
        if (center == null) return false;
        double h = size / 2;
        if (Math.abs(x - center.getX()) > h || Math.abs(z - center.getZ()) > h) return false;
        return poly == null || Zone.inside(poly, x, z);
    }

    public boolean inside(Location l) {
        if (center == null || l.getWorld() != center.getWorld()) return false;
        double h = size / 2, f = plugin.getConfig().getInt("최종구역.크기", 40) / 2.0 + 5;
        if (finalAt != null && Math.abs(l.getX() - finalAt.getX()) <= f && Math.abs(l.getZ() - finalAt.getZ()) <= f) return true;
        return Math.abs(l.getX() - center.getX()) <= h && Math.abs(l.getZ() - center.getZ()) <= h && (poly == null || Zone.inside(poly, l.getX(), l.getZ()) || Zone.dist(poly, l.getX(), l.getZ()) < 5);
    }

    /** 이번 경기 경기장(시작 크기) 안인지. 높이는 보지 않음 */
    public boolean inArena(Location l) {
        if (center == null || l.getWorld() != center.getWorld()) return false;
        return Math.max(Math.abs(l.getX() - center.getX()), Math.abs(l.getZ() - center.getZ())) <= size / 2 && (poly == null || Zone.inside(poly, l.getX(), l.getZ()));
    }

    public void restoreBorder() {
        prepGen++;
        cancelTasks();
        if (zoneTask != null) { zoneTask.cancel(); zoneTask = null; }
        for (java.util.UUID id : shown.keySet()) { var p = Bukkit.getPlayer(id); if (p != null) p.setWorldBorder(null); }
        shown.clear(); outCount.clear(); clearGlass(); poly = null; polyLocked = false; polyTarget = null; sqTarget = null;
        if (borderWorld == null) return;
        WorldBorder b = borderWorld.getWorldBorder();
        b.setCenter(oldCenter); b.setSize(oldSize); b.setDamageAmount(oldDamage);
        b.setDamageBuffer(oldBuffer); b.setWarningDistance(oldWarn);
        borderWorld = null;
        plugin.guard().removeBorder();
    }

    // ---------- 경계: 벽 보이기, 피해·밀기 ----------
    private static final double FAR = 5000; // 한 변만 보이게 하는 큰 자기장의 반

    /** 0.5초마다: 다각형 벽을 플레이어마다 보여 주고, 경계에 닿거나 밖에 있는 참가자는 피해 + 안으로 밀기, 그래도 밖이면 안으로 옮김 */
    private int tickN;
    /** 1.4.1: 자기장 피해 간격 (초, 0.5초 단위, 기본 1.5. 예전에는 0.5초마다). 사람마다 마지막으로 피해를 준 틱 */
    public static final double HURT_GAP_MIN = 0.5, HURT_GAP_MAX = 10, HURT_GAP_DEF = 1.5;
    public double hurtGap() { double v = Math.round(plugin.getConfig().getDouble("경기장.자기장피해간격", HURT_GAP_DEF) * 2) / 2.0; return Math.max(HURT_GAP_MIN, Math.min(HURT_GAP_MAX, v)); }
    public static String gapText(double v) { return v == Math.floor(v) ? String.valueOf((int) v) : String.valueOf(v); }
    /** 지금 들어가는 피해가 자기장 피해인지 (천벌 등) */
    public static boolean zoneHit;
    private final java.util.Map<java.util.UUID, Integer> lastHurt = new java.util.HashMap<>();
    /** 간격이 지났으면 피해를 주고 시각을 적음 (안팎을 들락거려도 간격에 한 번) */
    private void zoneHurt(org.bukkit.entity.Player p, double hurt) {
        if (hurt <= 0) return;
        Integer last = lastHurt.get(p.getUniqueId());
        if (last != null && tickN - last < Math.round(hurtGap() * 20)) return;
        lastHurt.put(p.getUniqueId(), tickN);
        // 1.4.1: 자기장 피해임을 표시 → 천벌의 자기장 피해 50% 감소가 실제로 적용됨 (예전에는 원인 없는 피해라 안 줄었음). 피해 크기는 예전처럼 갑옷에 안 줄어듦
        zoneHit = true;
        try { p.damage(hurt); } finally { zoneHit = false; }
    }

    /** 경계까지 거리 (안쪽 +, 밖 -). 진짜 월드보더 정사각형과 다각형 중 가까운 쪽 */
    private double edge(double x, double z) {
        WorldBorder b = borderWorld.getWorldBorder();
        double dSq = b.getSize() / 2 - Math.max(Math.abs(x - b.getCenter().getX()), Math.abs(z - b.getCenter().getZ()));
        List<double[]> v = finalStarted ? null : poly;
        double dPoly = v == null ? Double.MAX_VALUE : (Zone.inside(v, x, z) ? 1 : -1) * Zone.dist(v, x, z);
        return Math.min(dSq, dPoly);
    }

    private boolean guarded(org.bukkit.entity.Player p) {
        return plugin.game().fighting(p) && p.getGameMode() != org.bukkit.GameMode.SPECTATOR && p.getGameMode() != org.bukkit.GameMode.CREATIVE
                && !kr.yellowbear.yellowability.ability.Reaper.dueling(p); // 1.6.1: 사신 결투장(80칸 위)에 있는 동안은 자기장 피해·이동 없음
    }

    /** 자기장 밖이면 true (게임 중 경기장 월드에서만) */
    public boolean outside(Location l) {
        return borderWorld != null && l.getWorld() == borderWorld && edge(l.getX(), l.getZ()) < -0.05;
    }

    /** 순간이동(능력·엔더 진주·명령 등) 도착지가 자기장 밖이면 가장 가까운 안쪽 안전한 곳, 아니면 null */
    public Location keepInside(org.bukkit.entity.Player p, Location to) {
        if (borderWorld == null || to == null || to.getWorld() != borderWorld || !guarded(p) || edge(to.getX(), to.getZ()) >= -0.05) return null;
        return safeAt(to.getX(), to.getZ(), to);
    }

    /** 1.6.2: 몹을 능력으로 옮길 때도 자기장 밖이면 가장 가까운 안쪽으로 (게임 중에만). 안쪽이면 null */
    public Location keepInsideMob(Location to) {
        if (borderWorld == null || to == null || to.getWorld() != borderWorld || !plugin.game().running() || edge(to.getX(), to.getZ()) >= -0.05) return null;
        return safeAt(to.getX(), to.getZ(), to);
    }

    private Location safeAt(double x, double z, Location look) {
        WorldBorder b = borderWorld.getWorldBorder();
        double[] q = safe(x, z, b.getCenter().getX(), b.getCenter().getZ(), b.getSize() / 2, finalStarted ? null : poly);
        int bx = (int) Math.floor(q[0]), bz = (int) Math.floor(q[1]);
        return new Location(borderWorld, bx + 0.5, borderWorld.getHighestBlockYAt(bx, bz) + 1, bz + 0.5, look.getYaw(), look.getPitch());
    }

    /** 1.1.1: 이만큼(칸) 이상 밖이면 안쪽으로 이동, 그보다 가까우면 밀치기만 (월드보더 2칸, 직접 만든 자기장 1칸) */
    static final double FAR_OUT = 2.0, GLASS_OUT = 1.0;

    private void tick() {
        if (borderWorld == null) return;
        boolean slow = ++tickN % 10 == 0;
        WorldBorder b = borderWorld.getWorldBorder();
        double cx = b.getCenter().getX(), cz = b.getCenter().getZ(), h = b.getSize() / 2;
        List<double[]> v = finalStarted ? null : poly;
        if (slow) {
            for (java.util.UUID id : new ArrayList<>(shown.keySet())) { var q = Bukkit.getPlayer(id); shown.remove(id); if (q != null) q.setWorldBorder(null); }
            for (java.util.UUID id : new ArrayList<>(glass.keySet())) { var q = Bukkit.getPlayer(id); if (q == null || q.getWorld() != borderWorld || v == null) dropGlass(id, q); }
        }
        for (org.bukkit.entity.Player p : borderWorld.getPlayers()) {
            Location l = p.getLocation();
            double x = l.getX(), z = l.getZ();
            if (slow && v != null) glass(p, v);
            java.util.UUID id = p.getUniqueId();
            if (!guarded(p)) { outCount.remove(id); continue; }
            double d = edge(x, z);
            // 1.1.1: 월드보더는 2칸 이상, 직접 만든 자기장(빨간 유리 벽)은 1칸 이상 밖이면 피해 + 가장 가까운 안쪽으로 이동. 그보다 가까우면 이동 없이 피해 + 안쪽으로 밀치기
            double hurt = plugin.getConfig().getDouble("경기장.자기장피해", 2.0); // 1.3.1: 설정으로 (기본 2)
            if (d <= -(v != null ? GLASS_OUT : FAR_OUT)) { zoneHurt(p, hurt); kr.yellowbear.yellowability.ability.Fx.systemTeleport(p, safeAt(x, z, l)); outCount.remove(id); continue; }
            if (!slow) continue;
            if (d > 0.35) { outCount.remove(id); continue; }
            zoneHurt(p, hurt); // 1.4.1: 0.5초마다 → 간격(기본 1.5초)마다
            double[] q = safe(x, z, cx, cz, h, v);
            outCount.merge(id, 1, Integer::sum);
            { // 가까이 밖·경계 바로 안쪽(벽에 닿음): 이동 없이 피해 + 안쪽으로 밀치기
                org.bukkit.util.Vector push = new org.bukkit.util.Vector(q[0] - x, 0, q[1] - z);
                double k = pushScale(); // 1.2.0: 밀치기 세기 배율 (기본 0.5 = 예전의 절반)
                if (push.lengthSquared() > 1e-6) p.setVelocity(push.normalize().multiply(PUSH_SIDE * k).setY(PUSH_UP * k));
            }
        }
    }

    /** 1.2.0: 자기장 안으로 밀치는 기본 세기(옆, 위)와 config 배율 (경기장.자기장밀치기세기, 기본 0.5) */
    static final double PUSH_SIDE = 0.6, PUSH_UP = 0.25;
    private double pushScale() { return Math.max(0, Math.min(3, plugin.getConfig().getDouble("경기장.자기장밀치기세기", 0.5))); }

    /** 경기장 안에서 (x,z) 에 가장 가까운 곳 */
    private double[] safe(double x, double z, double cx, double cz, double h, List<double[]> v) {
        double in = Math.min(1.5, h / 2);
        double[] q = {Zone.clamp(x, cx - h + in, cx + h - in), Zone.clamp(z, cz - h + in, cz + h - in)};
        if (v != null) {
            double[] r = Zone.pull(v, q[0], q[1], in);
            if (r != null && Math.abs(r[0] - cx) <= h - 0.5 && Math.abs(r[1] - cz) <= h - 0.5) return r;
            if (r == null || !Zone.inside(v, q[0], q[1])) return new double[]{cx, cz};
        }
        return q;
    }

    // ---------- 빨간 유리 벽 (직접 만든 자기장, 플레이어마다 자기 화면에만) ----------
    private final Map<java.util.UUID, java.util.Set<Long>> glass = new HashMap<>();
    private static final org.bukkit.block.data.BlockData RED = Material.RED_STAINED_GLASS.createBlockData();
    private static long key(int x, int y, int z) { return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF); }
    private static int kx(long k) { return (int) (k >> 38) << 6 >> 6; }
    private static int kz(long k) { return (int) ((k >> 12) & 0x3FFFFFF) << 6 >> 6; }
    private static int ky(long k) { return (int) (k & 0xFFF) << 20 >> 20; }

    /** 확실히 안쪽(경계선 위가 아님) */
    private static boolean in(List<double[]> v, double x, double z) { return Zone.inside(v, x, z) && Zone.dist(v, x, z) > 0.01; }

    /** 주변 64칸 안 다각형 경계 바로 바깥 칸의 공기 자리에 빨간 유리 (발 아래 3칸 ~ 위 6칸) */
    static final int GLASS_R = 64;
    private void glass(org.bukkit.entity.Player p, List<double[]> v) {
        Location l = p.getLocation();
        int px = l.getBlockX(), py = l.getBlockY(), pz = l.getBlockZ(), R = GLASS_R;
        java.util.Set<Long> want = new java.util.HashSet<>();
        if (Zone.dist(v, l.getX(), l.getZ()) <= R + 2) for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            if (dx * dx + dz * dz > R * R) continue;
            int bx = px + dx, bz = pz + dz; double x = bx + 0.5, z = bz + 0.5;
            if (Zone.dist(v, x, z) > 1.5 || in(v, x, z)) continue; // 경계에서 먼 칸은 바로 건너뜀
            if (!borderWorld.isChunkLoaded(bx >> 4, bz >> 4)) continue; // 안 불러온 청크는 건너뜀
            boolean near = false;
            for (int ox = -1; ox <= 1 && !near; ox++) for (int oz = -1; oz <= 1 && !near; oz++) if ((ox != 0 || oz != 0) && in(v, x + ox, z + oz)) near = true;
            if (!near) continue;
            for (int y = py - 3; y <= py + 6; y++) if (borderWorld.getBlockAt(bx, y, bz).getType().isAir()) want.add(key(bx, y, bz));
        }
        java.util.Set<Long> old = glass.getOrDefault(p.getUniqueId(), java.util.Set.of());
        List<Long> back = new ArrayList<>(), red = new ArrayList<>();
        for (long k : old) if (!want.contains(k)) back.add(k);
        boolean all = resend.remove(p.getUniqueId()) | tickN % 40 == 0; // 2초마다 전부 다시 (순간이동·청크를 새로 받으면 가짜 블록이 지워지므로)
        for (long k : want) if (all || !old.contains(k)) red.add(k);
        send(p, back, false); send(p, red, true);
        glass.put(p.getUniqueId(), want);
    }

    /** 한 번에 묶어서 보냄 (청크 조각마다 한 묶음) */
    private void send(org.bukkit.entity.Player p, java.util.Collection<Long> keys, boolean red) {
        if (keys.isEmpty()) return;
        List<org.bukkit.block.BlockState> l = new ArrayList<>(keys.size());
        for (long k : keys) { org.bukkit.block.BlockState st = borderWorld.getBlockAt(kx(k), ky(k), kz(k)).getState(); if (red) st.setBlockData(RED); l.add(st); }
        p.sendBlockChanges(l);
    }

    private void dropGlass(java.util.UUID id, org.bukkit.entity.Player p) {
        java.util.Set<Long> old = glass.remove(id);
        if (old == null || p == null || borderWorld == null || p.getWorld() != borderWorld) return;
        send(p, old, false);
    }

    /** 순간이동하면 다음에 전부 다시 보냄 */
    public void forgetGlass(org.bukkit.entity.Player p) { resend.add(p.getUniqueId()); }
    private final java.util.Set<java.util.UUID> resend = new java.util.HashSet<>();

    /** 모두 원래 블록으로 (게임 끝, 최종 장소) */
    private void clearGlass() { for (java.util.UUID id : new ArrayList<>(glass.keySet())) dropGlass(id, Bukkit.getPlayer(id)); }

    /** 가장 가까운 다각형 변(볼록한 모서리면 두 변)을 이 플레이어에게만 보이는 진짜 자기장으로. 정사각형 자기장이 더 가까우면 그쪽 */
    private void wall(org.bukkit.entity.Player p, List<double[]> v, double x, double z, double dSq) {
        int i = Zone.nearest(v, x, z, true);
        double[] f = Zone.foot(v, i, x, z), n = Zone.inward(v, i);
        double dPoly = Math.hypot(x - f[0], z - f[1]);
        java.util.UUID id = p.getUniqueId();
        if (dSq <= dPoly || dPoly > 60) { if (shown.remove(id) != null) p.setWorldBorder(null); return; }
        int len = v.size(), vi = -1;
        double[] a = v.get(i), bb = v.get((i + 1) % len);
        if (f[0] == a[0] && f[1] == a[1]) vi = i; else if (f[0] == bb[0] && f[1] == bb[1]) vi = (i + 1) % len;
        double ccx, ccz;
        if (vi >= 0 && Zone.convex(v, vi)) { // 모서리: 두 변이 같이 보이게 정사각형 꼭짓점을 맞춤
            int j = vi == i ? (i - 1 + len) % len : (i + 1) % len;
            double[] m = Zone.inward(v, j), c = v.get(vi);
            ccx = c[0] + FAR * (n[0] + m[0]); ccz = c[1] + FAR * (n[1] + m[1]);
        } else if (n[0] != 0) { ccx = f[0] + n[0] * FAR; ccz = Math.round(z / 200) * 200; }
        else { ccx = Math.round(x / 200) * 200; ccz = f[1] + n[1] * FAR; }
        String key = ccx + "," + ccz;
        if (key.equals(shown.get(id))) return;
        WorldBorder wb = Bukkit.createWorldBorder();
        wb.setCenter(ccx, ccz);
        wb.setSize(FAR * 2);
        wb.setWarningDistance(5);
        wb.setDamageAmount(0);
        wb.setDamageBuffer(0);
        p.setWorldBorder(wb);
        shown.put(id, key);
    }

    private void cancelTasks() { tasks.forEach(BukkitTask::cancel); tasks.clear(); hideBar(); }

    // ---------- 1.1.1 자기장 보스바: 대기 중 "N초 뒤 줄어듭니다"(노랑), 줄어드는 중 "N초 남음"(빨강). 채팅 알림은 그대로 ----------
    private org.bukkit.boss.BossBar zoneBar;
    public boolean barOn() { return plugin.getConfig().getBoolean("자기장보스바", true); }

    private void hideBar() { if (zoneBar != null) { zoneBar.removeAll(); zoneBar.setVisible(false); zoneBar = null; } }

    /** 1.2.0: 보스바가 보는 지금 단계 (단계마다 시작할 때 정함) */
    private int barNo, barTotal; private boolean barLevels; private long barWaitEnd, barShrinkEnd, barWait, barShrink;
    private void setBarStage(int no, int total, boolean levels, long wait, long shrink) {
        long now = System.currentTimeMillis();
        barNo = no; barTotal = total; barLevels = levels; barWait = wait; barShrink = shrink;
        barWaitEnd = now + wait * 1000; barShrinkEnd = barWaitEnd + shrink * 1000;
    }

    /** 매초 지금 단계로 보스바 갱신. 마지막 단계가 끝나면 "최종 구역 크기"를 5초 보여 주고 없앰 */
    private void startBar() {
        hideBar();
        barNo = 0;
        if (!barOn()) return;
        zoneBar = Bukkit.createBossBar("", org.bukkit.boss.BarColor.YELLOW, org.bukkit.boss.BarStyle.SOLID);
        BukkitTask[] me = new BukkitTask[1];
        me[0] = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (zoneBar == null || finalStarted || borderWorld == null) { me[0].cancel(); hideBar(); return; }
            if (barNo == 0) return; // 첫 단계 전
            long now = System.currentTimeMillis(); String title; double prog; org.bukkit.boss.BarColor col = org.bukkit.boss.BarColor.YELLOW;
            String st = barLevels ? barNo + "/" + barTotal + "단계" : barNo + "단계";
            if (now < barWaitEnd) { long left = (barWaitEnd - now + 999) / 1000; title = "§e자기장 " + st + " §f· §e" + left + "초 §f뒤 줄어듭니다"; prog = left / (double) Math.max(1, barWait); }
            else if (now < barShrinkEnd) { long left = (barShrinkEnd - now + 999) / 1000; title = "§c자기장 줄어드는 중 §f· §c" + left + "초 §f남음 §7(" + st + ")"; prog = left / (double) Math.max(1, barShrink); col = org.bukkit.boss.BarColor.RED; }
            else if (barNo == barTotal) {
                if (now - barShrinkEnd >= 5000) { me[0].cancel(); hideBar(); return; }
                title = "§6자기장: 최종 구역 크기"; prog = 1; col = org.bukkit.boss.BarColor.WHITE;
            } else return; // 다음 단계가 막 시작되는 사이
            zoneBar.setTitle(title); zoneBar.setColor(col); zoneBar.setProgress(Math.max(0, Math.min(1, prog)));
            for (var p : Bukkit.getOnlinePlayers()) if (!zoneBar.getPlayers().contains(p)) zoneBar.addPlayer(p); // 관전자 포함 모두
            zoneBar.setVisible(true);
        }, 0L, 20L);
        tasks.add(me[0]);
    }

    // ---------- 저장 ----------
    private static Number num(Object o, Number def) { return o instanceof Number n ? n : def; }
    private static String fmt(Location l) { return "X" + l.getBlockX() + " Y" + l.getBlockY() + " Z" + l.getBlockZ(); }

    private void saveLoc(String path, Location l) {
        data.set(path + ".월드", l.getWorld().getName());
        data.set(path + ".x", l.getX()); data.set(path + ".y", l.getY()); data.set(path + ".z", l.getZ());
    }

    private Location loadLoc(String path) {
        ConfigurationSection s = data.getConfigurationSection(path);
        if (s == null) return null;
        World w = Bukkit.getWorld(s.getString("월드", ""));
        return w == null ? null : new Location(w, s.getDouble("x"), s.getDouble("y"), s.getDouble("z"));
    }

    private void save() {
        try { data.save(file); } catch (IOException e) { plugin.getLogger().warning("경기장.yml 저장 실패: " + e.getMessage()); }
    }
}
