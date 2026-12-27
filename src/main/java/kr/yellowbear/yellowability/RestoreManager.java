package kr.yellowbear.yellowability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * 맵 복원: 경기 중 블록이 처음 바뀔 때 원래 상태를 기억했다가 끝나면 되돌림.
 * 서버가 경기 중 꺼져도 복원할 수 있게 1분마다 파일(복원대기.yml)로 저장하고, 다음 실행 때 먼저 복원.
 */
public class RestoreManager {
    private static final BlockFace[] SIDES = {BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH,
            BlockFace.EAST, BlockFace.WEST};
    private final YellowAbility plugin;
    private final File file;
    private final LinkedHashMap<String, BlockState> original = new LinkedHashMap<>();
    private final Set<String> treeSeen = new HashSet<>();
    private boolean tracking;
    private BukkitTask saver;

    public RestoreManager(YellowAbility plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "복원대기.yml");
    }

    /** 1.6.6: 능력 써 보기(/ya try)로 바뀐 블록을 되돌리는 중 (써 보는 사람 근처만 기억) */
    private boolean trial;
    public boolean trial() { return trial; }
    public static final int TRIAL_RANGE = 64;

    /** 1.6.6: 첫 사람이 써 보기를 시작할 때. 경기와 같은 방법으로 기억하고 파일로도 저장 (서버가 갑자기 꺼져도 다음에 켤 때 되돌림) */
    public void startTrial() {
        if (tracking) return;
        start();
        trial = true;
    }

    /** 1.6.6: 마지막 사람이 써 보기를 끝낼 때: 바로 되돌림 */
    public void endTrial() {
        if (!trial) return;
        int n = original.size();
        restoreNow();
        if (n > 0) plugin.getLogger().info("능력 써 보기로 바뀐 블록 " + n + "개를 되돌렸어요.");
    }

    /** 1.6.8: 써 보기 중이고 이 블록이 써 보는 사람 근처(64칸)인지 */
    public boolean trialNear(Block b) { return trial && tracking && nearTrial(b.getWorld(), b.getX(), b.getY(), b.getZ()); }
    /** 1.6.8: 되돌릴 목록에 있는 칸인지 */
    public boolean recorded(Block b) { return tracking && original.containsKey(key(b.getWorld(), b.getX(), b.getY(), b.getZ())); }

    private boolean nearTrial(World w, int x, int y, int z) {
        for (UUID id : plugin.tryMode().all()) {
            org.bukkit.entity.Player p = Bukkit.getPlayer(id);
            if (p == null || p.getWorld() != w) continue;
            org.bukkit.Location l = p.getLocation();
            double dx = l.getX() - x, dy = l.getY() - y, dz = l.getZ() - z;
            if (dx * dx + dy * dy + dz * dz <= TRIAL_RANGE * TRIAL_RANGE) return true;
        }
        return false;
    }

    public void start() {
        trial = false;
        original.clear();
        treeSeen.clear();
        tracking = true;
        savedSize = 0;
        // 1.3.1: 1분 → 10초마다, 바뀐 것이 있을 때만 저장 (서버가 갑자기 꺼져도 복원 빠짐이 적게)
        saver = Bukkit.getScheduler().runTaskTimer(plugin, () -> { if (original.size() != savedSize) { savedSize = original.size(); saveFile(); } }, 200L, 200L);
    }

    public boolean tracking() { return tracking; }

    /** 1.6.7: 월드를 저장할 때 되돌릴 목록도 바로 저장 (그 사이에 서버가 튕겨도 저장된 월드와 목록이 어긋나지 않게) */
    public void flushNow() { if (tracking && original.size() != savedSize) { savedSize = original.size(); saveFile(); } }
    private int savedSize;

    /** 바뀌기 직전의 블록을 기억 (처음 한 번만) */
    public void record(Block b) {
        if (!tracking) return;
        if (trial) { if (!nearTrial(b.getWorld(), b.getX(), b.getY(), b.getZ())) return; } // 1.6.6
        else {
        org.bukkit.World gw = plugin.game() == null ? null : plugin.game().world(); // 1.6.5: 경기 월드만 (예전엔 다른 월드에서 지은 것까지 되돌렸음)
        if (gw != null && b.getWorld() != gw) return;
        }
        String k = key(b.getWorld(), b.getX(), b.getY(), b.getZ());
        if (!original.containsKey(k)) original.put(k, b.getState());
        if (Tag.LEAVES.isTagged(b.getType()) || Tag.LOGS.isTagged(b.getType())) recordLeaves(b);
    }

    /**
     * 줄기나 잎이 바뀌면 이어진 잎들의 "줄기까지 거리"도 바뀌고, 그 값이 7이면 잎이 떨어짐.
     * 되돌린 뒤 잎이 사라지지 않게, 나무가 처음 바뀌기 직전에 이어진 잎을 모두 기억 (한 번에 최대 5000칸)
     */
    private void recordLeaves(Block start) {
        if (!treeSeen.add(key(start.getWorld(), start.getX(), start.getY(), start.getZ()))) return;
        Deque<Block> todo = new ArrayDeque<>();
        todo.add(start);
        for (int n = 0; n < 5000 && !todo.isEmpty(); n++) {
            Block b = todo.poll();
            for (BlockFace f : SIDES) {
                Block o = b.getRelative(f);
                if (!Tag.LEAVES.isTagged(o.getType())) continue;
                String k = key(o.getWorld(), o.getX(), o.getY(), o.getZ());
                if (!treeSeen.add(k)) continue;
                if (!original.containsKey(k)) original.put(k, o.getState());
                todo.add(o);
            }
        }
        // 한도를 넘어 못 살펴본 잎은 다음에 다시 살펴봄
        for (Block b : todo) treeSeen.remove(key(b.getWorld(), b.getX(), b.getY(), b.getZ()));
    }

    /** 설치 이벤트처럼 블록이 이미 바뀐 뒤라면, 이벤트가 알려 주는 원래 상태를 기억 */
    public void record(BlockState before) {
        if (trial && !nearTrial(before.getWorld(), before.getX(), before.getY(), before.getZ())) return; // 1.6.6
        if (tracking) original.putIfAbsent(key(before.getWorld(), before.getX(), before.getY(), before.getZ()), before);
    }

    /** 부서지는 블록 + 붙어 있던 주변 블록(횃불·표지판 등)까지 기억 */
    public void recordWithNeighbours(Block b) {
        record(b);
        for (BlockFace f : SIDES) record(b.getRelative(f));
    }

    /** 기억한 블록을 모두 되돌림. 되돌리는 동안 물이 더 흐를 수 있어 잠시 뒤 한 번 더 되돌림. done 은 끝난 뒤 실행 */
    public void restore(Runnable done) { restorePass(1, done); }

    /** 1.6.6: 되돌리기 진행률 (첫 번째 되돌리기 0~90%, 물 흐름까지 한 번 더 90~100%). 되돌리는 중이 아니면 -1 */
    private int progPass, progDone, progTotal;
    private org.bukkit.boss.BossBar bar;
    public int progress() {
        if (progPass == 0) return -1;
        double f = progTotal <= 0 ? 1 : (double) progDone / progTotal;
        return (int) Math.min(100, Math.floor(progPass == 1 ? f * 90 : 90 + f * 10));
    }
    private void showBar() {
        if (!plugin.getConfig().getBoolean("자기장보스바", true)) { hideBar(); return; } // 자기장 보스바와 같은 설정으로 끄고 켬
        if (bar == null) bar = Bukkit.createBossBar("", org.bukkit.boss.BarColor.GREEN, org.bukkit.boss.BarStyle.SOLID);
        int pc = Math.max(0, progress());
        bar.setTitle("§a맵을 되돌리는 중 §f· §e" + pc + "%");
        bar.setProgress(pc / 100.0);
        for (org.bukkit.entity.Player p : Bukkit.getOnlinePlayers()) if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
        bar.setVisible(true);
    }
    private void hideBar() { if (bar != null) { bar.removeAll(); bar.setVisible(false); bar = null; } }

    private void restorePass(int pass, Runnable done) {
        if (saver != null) { saver.cancel(); saver = null; }
        List<BlockState> list = new ArrayList<>(original.values());
        Collections.reverse(list);
        Iterator<BlockState> it = list.iterator();
        int total = list.size();
        progPass = pass; progDone = 0; progTotal = total;
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            int n = 0;
            while (it.hasNext() && n++ < 3000) { it.next().update(true, false); progDone++; }
            showBar();
            if (!it.hasNext()) {
                task.cancel();
                if (pass == 1) { restorePass(2, done); return; }
                progPass = 0; hideBar();
                tracking = false;
                original.clear();
                file.delete();
                plugin.getLogger().info("맵 복원 완료: 블록 " + total + "개");
                if (done != null) done.run();
            }
        }, pass == 1 ? 1L : 10L, 1L);
    }

    /** 서버가 꺼질 때: 한 번에 즉시 복원 */
    public void restoreNow() {
        tracking = false;
        trial = false;
        if (saver != null) { saver.cancel(); saver = null; }
        List<BlockState> list = new ArrayList<>(original.values());
        original.clear();
        Collections.reverse(list);
        for (BlockState st : list) st.update(true, false);
        file.delete();
    }

    /** 경기 중 서버가 꺼졌을 때 남은 복원 기록을 되살려 복원 */
    public void restoreLeftover() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection s = y.getConfigurationSection("블록");
        int count = 0;
        YamlConfiguration keep = new YamlConfiguration(); // 1.3.1: 아직 안 불러온 월드의 블록은 지우지 않고 남겨 둠
        if (s != null) for (String k : s.getKeys(false)) {
            String[] p = k.split(";");
            World w = Bukkit.getWorld(p[0]);
            if (w == null) { keep.set("블록." + k, s.getConfigurationSection(k)); continue; }
            Block b = w.getBlockAt(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
            b.setBlockData(Bukkit.createBlockData(s.getString(k + ".data")), false);
            List<?> items = s.getList(k + ".items");
            if (items != null && b.getState() instanceof Container c) {
                org.bukkit.inventory.Inventory inv = c instanceof org.bukkit.block.Chest ch ? ch.getBlockInventory() : c.getInventory(); // 1.6.5: 큰 상자도 반쪽(27칸)씩 (예전엔 큰 상자 전체에 덮어써 다른 반쪽이 지워졌음)
                ItemStack[] arr = new ItemStack[inv.getSize()];
                for (int i = 0; i < Math.min(arr.length, items.size()); i++)
                    if (items.get(i) instanceof ItemStack is) arr[i] = is;
                inv.setContents(arr);
            }
            if (b.getState() instanceof Sign sg && s.isConfigurationSection(k + ".sign")) {
                for (Side side : Side.values()) {
                    List<String> lines = s.getStringList(k + ".sign." + side);
                    for (int i = 0; i < Math.min(4, lines.size()); i++) sg.getSide(side).setLine(i, lines.get(i));
                }
                sg.update(true, false);
            }
            count++;
        }
        if (keep.getConfigurationSection("블록") != null) {
            try { keep.save(file); } catch (IOException ex) { plugin.getLogger().warning("복원대기.yml 저장 실패"); }
            plugin.getLogger().warning("아직 불러오지 않은 월드의 블록은 복원대기.yml 에 남겨 뒀어요. 그 월드를 불러온 뒤 서버를 다시 켜면 복원돼요.");
        } else file.delete();
        plugin.getLogger().info("지난 경기에서 못 끝낸 맵 복원 완료: 블록 " + count + "개");
    }

    private void saveFile() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<String, BlockState> e : original.entrySet()) {
            BlockState st = e.getValue();
            String k = "블록." + e.getKey();
            y.set(k + ".data", st.getBlockData().getAsString());
            if (st instanceof Container c) y.set(k + ".items", Arrays.asList(c.getSnapshotInventory().getContents()));
            if (st instanceof Sign sg) for (Side side : Side.values())
                y.set(k + ".sign." + side, Arrays.asList(sg.getSide(side).getLines()));
        }
        try { y.save(file); } catch (IOException ex) { plugin.getLogger().warning("복원대기.yml 저장 실패"); }
    }

    private static String key(World w, int x, int y, int z) { return w.getName() + ";" + x + ";" + y + ";" + z; }

    public static boolean sameWorld(Location a, World w) { return a.getWorld() == w; }
}
