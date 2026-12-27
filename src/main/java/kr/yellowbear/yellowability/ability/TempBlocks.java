package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.YellowAbility;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFromToEvent;

import java.util.*;

/**
 * 1.3.2: 기술이 잠깐 바꾸는 블록 (얼음 여왕 얼음 바닥, 포세이돈 물 경기장).
 * 바꾸기 전 상태를 기억해 지속이 끝나면 되돌리고, 경기 복원(RestoreManager)에도 기록해 경기가 끝나거나 서버가 꺼져도 되돌아감.
 * 이렇게 바꾼 블록은 부술 수 없고, 물은 흐르지 않음.
 */
public final class TempBlocks implements Listener {
    private static final Map<Block, BlockState> ALL = new HashMap<>();
    private static boolean listening;

    /** 한 번에 바꾼 블록 묶음 */
    public static final class Set {
        private final List<Block> blocks = new ArrayList<>();
        public boolean contains(Block b) { return ALL.containsKey(b) && blocks.contains(b); }
        public int size() { return blocks.size(); }

        /** b 를 data 로 바꿈. 이미 다른 기술이 바꾼 블록·상자 같은 블록·기반암은 건드리지 않음 */
        public boolean put(Block b, BlockData data) {
            if (!listening) { listening = true; org.bukkit.Bukkit.getPluginManager().registerEvents(new TempBlocks(), YellowAbility.get()); }
            if (ALL.containsKey(b)) return false;
            BlockState st = b.getState();
            if (st instanceof org.bukkit.block.TileState || b.getType() == Material.BEDROCK || b.getType() == Material.BARRIER) return false;
            if (!b.getWorld().getWorldBorder().isInside(b.getLocation())) return false;
            YellowAbility.get().restore().record(b);
            ALL.put(b, st);
            blocks.add(b);
            b.setBlockData(data, false);
            saveLater();
            return true;
        }

        /** 모두 원래대로 (물이 먼저 사라지게 위에서부터) */
        public void restore() {
            blocks.sort(Comparator.comparingInt(Block::getY).reversed());
            for (Block b : blocks) { BlockState st = ALL.remove(b); if (st != null) st.update(true, false); }
            blocks.clear();
            saveLater();
        }
    }

    // 1.6.2: 경기 밖(/ya give)에서 쓴 임시 블록도 서버가 꺼지거나 멈춘 뒤 되돌아가게 원래 블록을 파일에 적어 둠
    private static java.io.File file() { return new java.io.File(YellowAbility.get().getDataFolder(), "임시블록.yml"); }

    private static boolean saving;
    /** 한 번에 블록 수백 개를 바꿔도 파일은 한 틱에 한 번만 씀 */
    private static void saveLater() {
        if (saving) return;
        saving = true;
        try { org.bukkit.Bukkit.getScheduler().runTask(YellowAbility.get(), () -> { saving = false; save(); }); }
        catch (IllegalStateException off) { saving = false; save(); } // 플러그인이 꺼지는 중
    }

    private static void save() {
        org.bukkit.configuration.file.YamlConfiguration y = new org.bukkit.configuration.file.YamlConfiguration();
        List<String> l = new ArrayList<>();
        for (Map.Entry<Block, BlockState> e : ALL.entrySet()) {
            Block b = e.getKey();
            l.add(b.getWorld().getName() + ";" + b.getX() + ";" + b.getY() + ";" + b.getZ() + ";" + e.getValue().getBlockData().getAsString());
        }
        y.set("블록", l);
        try { if (!l.isEmpty() || file().exists()) y.save(file()); } catch (java.io.IOException ex) { YellowAbility.get().getLogger().warning("임시 블록 기록을 저장하지 못했어요: " + ex.getMessage()); }
    }

    /** 서버가 꺼질 때: 남은 임시 블록을 모두 되돌림 */
    public static void restoreAll() {
        if (ALL.isEmpty()) return;
        List<Block> l = new ArrayList<>(ALL.keySet());
        l.sort(Comparator.comparingInt(Block::getY).reversed());
        for (Block b : l) { BlockState st = ALL.remove(b); if (st != null) st.update(true, false); }
        save();
    }

    /** 서버를 켤 때: 지난번에 되돌리지 못한 임시 블록(서버가 갑자기 멈춘 경우)을 되돌림 */
    public static int recover() {
        if (!file().exists()) return 0;
        org.bukkit.configuration.file.YamlConfiguration y = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file());
        List<String> l = y.getStringList("블록");
        if (l.isEmpty()) return 0;
        int n = 0;
        for (String s : l) {
            String[] a = s.split(";", 5);
            if (a.length < 5) continue;
            org.bukkit.World w = org.bukkit.Bukkit.getWorld(a[0]);
            if (w == null) continue;
            try { w.getBlockAt(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3])).setBlockData(org.bukkit.Bukkit.createBlockData(a[4]), false); n++; }
            catch (IllegalArgumentException ignored) { }
        }
        y.set("블록", new ArrayList<String>());
        try { y.save(file()); } catch (java.io.IOException ignored) { }
        if (n > 0) YellowAbility.get().getLogger().info("지난번에 남은 임시 블록 " + n + "개를 되돌렸어요.");
        return n;
    }

    public static boolean isTemp(Block b) { return ALL.containsKey(b); }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) { if (ALL.containsKey(e.getBlock()) || ALL.containsKey(e.getToBlock())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) { if (ALL.containsKey(e.getBlock())) e.setCancelled(true); }

    /** 1.6.5: TNT·크리퍼 같은 폭발도 임시 블록(부술 수 없는 벽)은 못 부숨 */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onExplode(org.bukkit.event.entity.EntityExplodeEvent e) { if (!ALL.isEmpty()) e.blockList().removeIf(ALL::containsKey); }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBlockExplode(org.bukkit.event.block.BlockExplodeEvent e) { if (!ALL.isEmpty()) e.blockList().removeIf(ALL::containsKey); }
}
