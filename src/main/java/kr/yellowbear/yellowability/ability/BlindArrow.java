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

/** 실명 화살 (1.3.2: 눈가림 화살에서 이름 바꿈): 맞으면 앞이 안 보임 */
public class BlindArrow extends Ability {
    public BlindArrow() {
        super("blindarrow", "실명 화살", Grade.C, Kind.ACTIVE, Effect.INSTANT, Trigger.BOW_SHOOT, 5, 0,
                "쏜 화살에 맞은 적이 4초 동안 앞을 거의 못 봄 (실명)", null);
    }

    @Override
    public boolean useBow(Player p, EntityShootBowEvent e) {
        if (!(e.getProjectile() instanceof AbstractArrow a)) return false;
        a.setMetadata("ya_skill", new org.bukkit.metadata.FixedMetadataValue(plugin(), id));
        return true;
    }

    @Override
    public void onLand(Player p, Projectile proj, ProjectileHitEvent e) {
        if (!(e.getHitEntity() instanceof LivingEntity t) || !hostile(p, t)) return;
        effect(t, PotionEffectType.BLINDNESS, 4, 1);
        t.getWorld().spawnParticle(Particle.SQUID_INK, t.getEyeLocation(), 25, 0.3, 0.3, 0.3, 0.02);
        t.getWorld().playSound(t.getLocation(), Sound.ENTITY_SQUID_SQUIRT, 1f, 1f);
    }
}
