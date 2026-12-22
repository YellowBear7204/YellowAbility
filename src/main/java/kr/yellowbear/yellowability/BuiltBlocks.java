package kr.yellowbear.yellowability;

import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;

/** 사람이 지은 블록인지 판단 (자동 경기장 탐색용) */
public final class BuiltBlocks {
    private BuiltBlocks() {}

    private static final String[] PARTS = {"PLANKS", "BRICK", "CONCRETE", "GLAZED_TERRACOTTA", "GLASS", "WOOL",
            "CARPET", "_STAIRS", "_SLAB", "_FENCE", "_WALL", "DOOR", "LANTERN", "TORCH", "BOOKSHELF", "_BED",
            "CHEST", "CRAFTING_TABLE", "FURNACE", "SMOOTH_", "POLISHED_", "QUARTZ", "IRON_BARS", "CHISELED_",
            "CUT_", "STONE_BRICK", "COBBLESTONE", "LADDER", "SIGN", "BANNER", "GLOWSTONE", "SEA_LANTERN",
            "STRIPPED_", "PANE", "BARREL", "ANVIL", "IRON_BLOCK", "GOLD_BLOCK", "SMOOTH_STONE"};

    public static boolean isBuilt(Material m) {
        if (m.isAir()) return false;
        String n = m.name();
        for (String p : PARTS) if (n.contains(p)) return true;
        return false;
    }

    /** 청크를 4칸 간격(16개 기둥)으로 표본 조사: 맨 위 블록부터 아래 8칸 중 지은 블록 수 */
    public static int chunkScore(ChunkSnapshot s, int minY) {
        int score = 0;
        for (int x = 1; x < 16; x += 4)
            for (int z = 1; z < 16; z += 4) {
                int top = s.getHighestBlockYAt(x, z);
                for (int y = top; y > top - 8 && y >= minY; y--) {
                    if (isBuilt(s.getBlockType(x, y, z))) { score++; break; }
                }
            }
        return score;
    }
}
