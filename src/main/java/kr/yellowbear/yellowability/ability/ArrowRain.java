package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 화살비 (B): 화살이 맞은 곳에 화살 비 */
public class ArrowRain extends Ability {
    public ArrowRain() {
        super("arrowrain", "화살비", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.BOW_SHOOT, 10, 3,
                "쏜 화살이 맞은 곳에 화살 비가 내림 (3초 동안)\n- 범위: 맞은 곳 5칸 안\n- 0.5초마다 범위 안 적의 머리 위에도 한 발씩\n- 내린 화살은 주울 수 없음", null);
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
        Random rnd = new Random();
        repeat(p, 2, duration() * 10, i -> {
            List<Location> from = new ArrayList<>();
            for (int n = 0; n < 2; n++) {
                double ang = rnd.nextDouble() * Math.PI * 2, r = Math.sqrt(rnd.nextDouble()) * 5;
                from.add(at.clone().add(Math.cos(ang) * r, 12, Math.sin(ang) * r));
            }
            // 넓은 범위에 흩어지면 거의 안 맞으므로, 0.5초마다 범위 안 적의 머리 위에도 한 발씩 (움직이면 피할 수 있음)
            if (i % 5 == 0) for (LivingEntity t : enemies(p, at, 5)) from.add(t.getLocation().add(0, 12, 0));
            for (Location l : from) {
                Arrow x = track(p, at.getWorld().spawnArrow(l, new Vector(0, -1, 0), 1.6f, 0f));
                x.setShooter(p);
                x.setDamage(1);
                x.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                Bukkit.getScheduler().runTaskLater(plugin(), x::remove, 100L);
            }
            return true;
        });
        at.getWorld().playSound(at, Sound.ENTITY_ARROW_SHOOT, 1.5f, 0.6f);
    }
}
