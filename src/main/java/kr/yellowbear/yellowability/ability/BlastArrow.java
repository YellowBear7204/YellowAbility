package kr.yellowbear.yellowability.ability;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

/** 폭발 화살 (A): 터지는 화살 */
public class BlastArrow extends Ability {
    public BlastArrow() {
        super("blastarrow", "폭발 화살", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.BOW_SHOOT, 10, 0,
                "쏜 화살이 맞은 곳에서 터짐 (3칸)\n- 3칸 안의 적: 피해 5\n- 3칸 안 블록이 부서져 아이템으로 떨어짐\n- 부서진 블록은 경기 후 복원", null);
    }

    @Override
    public boolean useBow(Player p, EntityShootBowEvent e) {
        if (!(e.getProjectile() instanceof AbstractArrow a)) return false;
        a.setMetadata("ya_skill", new org.bukkit.metadata.FixedMetadataValue(plugin(), id));
        return true;
    }

    @Override
    public void onLand(Player p, Projectile proj, ProjectileHitEvent e) {
        Location at = e.getHitEntity() != null ? e.getHitEntity().getLocation() : proj.getLocation();
        at.getWorld().spawnParticle(Particle.EXPLOSION, at, 3, 0.6, 0.4, 0.6, 0);
        at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 1.4f);
        Bukkit.getScheduler().runTask(plugin(), () -> { // 화살 자체의 피해가 들어간 다음에
            if (holds(p)) for (LivingEntity t : enemies(p, at, 3)) hurt(p, t, 5);
            if (holds(p) && plugin().game().fighting(p)) Blast.blocks(plugin(), at, 3, 4f); // 1.1.1: 블록이 부서지는 폭발
        });
    }
}
