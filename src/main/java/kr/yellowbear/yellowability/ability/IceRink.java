package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

/** 빙판 (B, 1.6.0): 철괴 우클릭 = 내 주변 6칸 바닥을 얼음으로 (8초), 끝나면 원래 블록. 나: 그동안 신속 I */
public class IceRink extends Ability {
    static final int SEC = 8, R = 6;

    public IceRink() {
        super("icerink", "빙판", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 25, SEC,
                "내 주변 6칸의 바닥을 얼음으로 바꿈 (8초 동안)\n- 끝나면 원래 블록으로 돌아옴\n- 나: 그동안 신속 I",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Block c = p.getLocation().getBlock();
        TempBlocks.Set set = new TempBlocks.Set();
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            if (dx * dx + dz * dz > R * R) continue;
            for (int dy = 1; dy >= -3; dy--) {
                Block b = c.getRelative(dx, dy, dz);
                if (!b.getType().isSolid() || !b.getRelative(0, 1, 0).isPassable()) continue;
                set.put(b, Material.PACKED_ICE.createBlockData());
                break;
            }
        }
        buff(p, PotionEffectType.SPEED, SEC, 1);
        Location at = c.getLocation();
        p.getWorld().playSound(at, Sound.BLOCK_GLASS_PLACE, 2f, 0.6f);
        Bukkit.getScheduler().runTaskLater(plugin(), set::restore, SEC * 20L);
        return true;
    }
}
