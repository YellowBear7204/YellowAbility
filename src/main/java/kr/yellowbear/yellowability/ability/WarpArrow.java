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

/** 이동 화살 (B): 화살 있는 곳으로 */
public class WarpArrow extends Ability {
    public WarpArrow() {
        super("warparrow", "이동 화살", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.BOW_SHOOT, 5, 0,
                "쏜 화살이 떨어진 곳으로 순간이동\n- 적을 맞히면 그 적이 있는 곳으로\n- 설 자리가 없으면 이동하지 않음", "낙하 피해 50% 감소");
    }

    @Override
    public boolean useBow(Player p, EntityShootBowEvent e) {
        if (!(e.getProjectile() instanceof AbstractArrow a)) return false;
        a.setMetadata("ya_skill", new org.bukkit.metadata.FixedMetadataValue(plugin(), id));
        return true;
    }

    @Override
    public void onLand(Player p, Projectile proj, ProjectileHitEvent e) {
        Location to = e.getHitEntity() != null ? e.getHitEntity().getLocation() : proj.getLocation();
        if (e.getHitEntity() == null) { // 벽 속으로 들어가지 않게 날아온 쪽으로 조금 물림
            Vector back = proj.getVelocity().lengthSquared() > 0.001 ? proj.getVelocity().normalize().multiply(-0.4) : new Vector(0, 0.4, 0);
            for (int i = 0; i < 8 && !free(to); i++) to.add(back);
            if (!free(to)) { fail(p, "그곳에는 설 자리가 없어요"); return; }
        }
        to.setYaw(p.getLocation().getYaw());
        to.setPitch(p.getLocation().getPitch());
        Bukkit.getScheduler().runTask(plugin(), () -> {
            if (!holds(p) || p.isDead() || to.getWorld() != p.getWorld()) return;
            p.getWorld().spawnParticle(Particle.PORTAL, p.getLocation().add(0, 1, 0), 50, 0.4, 0.8, 0.4, 0.3);
            p.teleport(to);
            p.setFallDistance(0);
            p.getWorld().playSound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
        });
    }

    private static boolean free(Location l) { return l.getBlock().isPassable() && l.clone().add(0, 1, 0).getBlock().isPassable(); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * 0.5);
    }
}
