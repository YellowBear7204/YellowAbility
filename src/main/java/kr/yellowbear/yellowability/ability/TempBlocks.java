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
            return true;
        }

        /** 모두 원래대로 (물이 먼저 사라지게 위에서부터) */
        public void restore() {
            blocks.sort(Comparator.comparingInt(Block::getY).reversed());
            for (Block b : blocks) { BlockState st = ALL.remove(b); if (st != null) st.update(true, false); }
            blocks.clear();
        }
    }

    public static boolean isTemp(Block b) { return ALL.containsKey(b); }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) { if (ALL.containsKey(e.getBlock()) || ALL.containsKey(e.getToBlock())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) { if (ALL.containsKey(e.getBlock())) e.setCancelled(true); }
}
