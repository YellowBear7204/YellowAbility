package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 천둥 발걸음 (A, 1.6.0): 철괴 우클릭 = 바라보는 곳으로 순간이동 (최대 12칸), 떠난 자리와 도착한 자리 3칸 안의 적에게 피해 5 */
public class ThunderStep extends Ability {
    public ThunderStep() {
        super("thunderstep", "천둥 발걸음", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 25, 0,
                "바라보는 곳으로 순간이동 (최대 12칸)\n- 떠난 자리와 도착한 자리 3칸 안의 적에게 피해 5",
                null);
    }

    void boom(Player p, Location c) {
        c.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, c.clone().add(0, 1, 0), 40, 1, 1, 1, 0.1);
        c.getWorld().playSound(c, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.8f, 1.6f);
        for (LivingEntity t : enemies(p, c, 3)) { t.setNoDamageTicks(0); hurt(p, t, 5); }
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        var dir = p.getEyeLocation().getDirection();
        var r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), dir, 12, org.bukkit.FluidCollisionMode.NEVER, true);
        Location to = r != null ? r.getHitPosition().toLocation(p.getWorld()).subtract(dir.clone().multiply(0.6)) : p.getEyeLocation().add(dir.clone().multiply(12));
        to.subtract(0, 1.2, 0);
        Location dst = Fx.free(to);
        dst.setYaw(p.getLocation().getYaw()); dst.setPitch(p.getLocation().getPitch());
        Location from = p.getLocation().clone();
        boom(p, from);
        p.teleport(dst);
        p.setFallDistance(0);
        boom(p, dst);
        return true;
    }
}
