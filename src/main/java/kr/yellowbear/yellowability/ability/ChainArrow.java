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

/** 사슬 화살 (B): 맞은 적을 끌어옴 */
public class ChainArrow extends Ability {
    public ChainArrow() {
        super("chainarrow", "사슬 화살", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.BOW_SHOOT, 5, 0,
                "쏜 화살에 맞은 적을 내 쪽으로 끌어당김\n- 맞은 적: 구속 II 2초", null);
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
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { // 화살의 밀침이 끝난 다음에
            if (!holds(p) || !hostile(p, t) || t.getWorld() != p.getWorld()) return;
            Vector d = p.getLocation().toVector().subtract(t.getLocation().toVector());
            double far = d.length();
            if (far > 1) shove(p, t, d.normalize().multiply(Math.min(2.2, 0.5 + far * 0.12)).setY(Math.min(0.7, 0.3 + far * 0.02)));
            effect(t, PotionEffectType.SLOWNESS, 2, 2);
            t.getWorld().playSound(t.getLocation(), Sound.BLOCK_CHAIN_BREAK, 1f, 0.8f);
        }, 2L);
    }
}
