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

/** 아르테미스 (SS): 쫓아가는 달빛 화살 */
public class Artemis extends Ability {
    public Artemis() {
        super("artemis", "아르테미스", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.BOW_SHOOT, 10, 0,
                "활을 끝까지 당겨 쏘면 화살이 적을 쫓아감\n- 화살 30칸 안의 보이는 가장 가까운 적을 쫓음\n- 맞은 적: 추가 피해 4 + 발광 10초\n- 화살은 3초 뒤 사라짐\n- 덜 당기면 보통 화살 (쿨타임 없음)", "내 화살에 맞은 적: 발광 3초\n- 밤에는 나: 신속 I");
    }

    @Override
    public boolean useBow(Player p, EntityShootBowEvent e) {
        if (e.getForce() < 2.7 || !(e.getProjectile() instanceof AbstractArrow a)) return false; // 끝까지 당겼을 때만
        a.setMetadata("ya_skill", new org.bukkit.metadata.FixedMetadataValue(plugin(), id));
        track(p, a);
        a.setGravity(false);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 1f, 0.8f);
        repeat(p, 1, 60, i -> { // 1.6.3: 주인이 죽거나 능력을 잃어도 남지 않게 (onStop)
            if (!a.isValid() || a.isInBlock()) return false;
            if (i == 59) { a.remove(); return false; } // 끝없이 날아가지 않게
            Vector v = a.getVelocity();
            double speed = 2.2, near = 31;
            Vector best = null;
            for (LivingEntity t : enemies(p, a.getLocation(), 30)) {
                Vector d = t.getLocation().add(0, t.getHeight() * 0.6, 0).toVector().subtract(a.getLocation().toVector());
                if (d.length() < near && d.length() > 0.01 && a.getWorld().rayTraceBlocks(a.getLocation(), d.clone().normalize(), d.length(), FluidCollisionMode.NEVER, true) == null) { near = d.length(); best = d; }
            }
            if (best != null) {
                double w = near < 6 ? 0.9 : 0.35;
                a.setVelocity(v.normalize().multiply(1 - w).add(best.normalize().multiply(w)).normalize().multiply(Math.min(speed, Math.max(0.8, near))));
            }
            a.getWorld().spawnParticle(Particle.END_ROD, a.getLocation(), 2, 0.02, 0.02, 0.02, 0);
            return true;
        }, a::remove);
        return true;
    }

    @Override
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) {
        if (e.getEntity() instanceof LivingEntity t && proj instanceof AbstractArrow && !proj.hasMetadata("ya_skill")) effect(t, PotionEffectType.GLOWING, 3, 1);
    }

    @Override
    public void onLand(Player p, Projectile proj, ProjectileHitEvent e) {
        if (!(e.getHitEntity() instanceof LivingEntity t)) return;
        Bukkit.getScheduler().runTask(plugin(), () -> { if (holds(p) && hurt(p, t, 4)) effect(t, PotionEffectType.GLOWING, 10, 1); });
    }

    @Override
    public void onSecond(Player p, long sec) {
        long time = p.getWorld().getTime();
        if (night(time)) buff(p, PotionEffectType.SPEED, 1.5, 1);
    }
}
