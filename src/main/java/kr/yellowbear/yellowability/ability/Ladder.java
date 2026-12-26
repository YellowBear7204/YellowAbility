package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 사다리 (C, 1.6.0): 철괴 우클릭 = 바라보는 벽(5칸)에 사다리 (높이 8칸, 10초), 끝나면 사라짐 */
public class Ladder extends Ability {
    static final int SEC = 10;

    public Ladder() {
        super("ladder", "사다리", Grade.C, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 15, SEC,
                "바라보는 벽에 사다리를 놓음 (높이 8칸, 10초 동안)\n- 끝나면 사라짐",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        var r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 5, org.bukkit.FluidCollisionMode.NEVER, true);
        if (r == null || r.getHitBlock() == null || r.getHitBlockFace() == null) return fail(p, "가까운 벽을 바라봐 주세요");
        BlockFace face = r.getHitBlockFace();
        if (face == BlockFace.UP || face == BlockFace.DOWN) return fail(p, "벽의 옆면을 바라봐 주세요");
        Block wall = r.getHitBlock();
        // 발 높이부터 쌓기: 맞은 벽 블록이 눈높이여도 아래로 내려가며 시작점을 찾음
        int footY = p.getLocation().getBlockY();
        Block start = wall.getWorld().getBlockAt(wall.getX(), Math.min(wall.getY(), footY), wall.getZ());
        TempBlocks.Set set = new TempBlocks.Set();
        for (int i = 0; i < 8; i++) {
            Block w = start.getRelative(0, i, 0), at = w.getRelative(face);
            if (!w.getType().isSolid() || !(at.getType().isAir() || at.getType() == Material.WATER)) { if (set.size() > 0) break; else continue; }
            org.bukkit.block.data.type.Ladder d = (org.bukkit.block.data.type.Ladder) Material.LADDER.createBlockData();
            d.setFacing(face);
            d.setWaterlogged(at.getType() == Material.WATER);
            set.put(at, d);
        }
        if (set.size() == 0) return fail(p, "사다리를 놓을 수 없는 벽이에요");
        p.getWorld().playSound(wall.getLocation(), Sound.BLOCK_LADDER_PLACE, 1.5f, 1f);
        Bukkit.getScheduler().runTaskLater(plugin(), set::restore, SEC * 20L);
        return true;
    }
}
