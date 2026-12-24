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

/** 아폴론 (SS): 태양 화살 */
public class Apollo extends Ability {
    public Apollo() {
        super("apollo", "아폴론", Grade.SS, Kind.PASSIVE, Effect.AUTO, null, 0, org.bukkit.Material.BOW,
                "활로 쏘는 모든 화살이 태양 화살: 맞은 적에게 추가 피해 3 + 불 5초. 낮에 하늘이 보이는 곳에 있으면 재생 I (밤 = 마크 시간 12300~23850, 비가 오면 꺼짐)", SAME);
    }

    @Override
    public boolean bowUser() { return true; }

    /** 패시브지만 활 1개 + 화살 64개는 받음 */
    @Override
    public java.util.List<org.bukkit.inventory.ItemStack> giveItems() {
        return new java.util.ArrayList<>(java.util.List.of(new org.bukkit.inventory.ItemStack(org.bukkit.Material.BOW, 1), new org.bukkit.inventory.ItemStack(org.bukkit.Material.ARROW, 64)));
    }

    /** 조건·쿨타임 없이 쏘는 화살마다 태양 화살 */
    @Override
    public void onShoot(Player p, EntityShootBowEvent e) {
        if (!(e.getProjectile() instanceof AbstractArrow a)) return;
        a.setMetadata("ya_skill", new org.bukkit.metadata.FixedMetadataValue(plugin(), id));
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1f, 1.5f);
        repeat(p, 1, 60, i -> {
            if (!a.isValid() || a.isInBlock()) return false;
            a.getWorld().spawnParticle(Particle.FLAME, a.getLocation(), 4, 0.05, 0.05, 0.05, 0.01);
            return true;
        });
    }

    @Override
    public void onLand(Player p, Projectile proj, ProjectileHitEvent e) {
        Location at = e.getHitEntity() != null ? e.getHitEntity().getLocation() : proj.getLocation();
        at.getWorld().spawnParticle(Particle.FLASH, at.clone().add(0, 1, 0), 1);
        at.getWorld().spawnParticle(Particle.FLAME, at.clone().add(0, 1, 0), 60, 1.5, 0.8, 1.5, 0.05);
        at.getWorld().playSound(at, Sound.ITEM_FIRECHARGE_USE, 1.2f, 0.7f);
        Bukkit.getScheduler().runTask(plugin(), () -> { // 화살 자체의 피해가 들어간 다음에
            if (!holds(p)) return;
            if (e.getHitEntity() instanceof LivingEntity t && hurt(p, t, 3)) t.setFireTicks(Math.max(t.getFireTicks(), 100));
        });
    }

    @Override
    public void onSecond(Player p, long sec) {
        long time = p.getWorld().getTime();
        if (night(time) || p.getWorld().hasStorm() || p.getEyeLocation().getBlock().getLightFromSky() < 15) return;
        var now = p.getPotionEffect(PotionEffectType.REGENERATION);
        if (now == null || now.getDuration() < 5) buff(p, PotionEffectType.REGENERATION, 5.2, 1); // 매초 새로 걸면 회복이 너무 자주 되므로 끝날 때만
    }
}
