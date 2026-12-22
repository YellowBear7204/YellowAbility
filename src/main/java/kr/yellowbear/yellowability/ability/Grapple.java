package kr.yellowbear.yellowability.ability;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** 갈고리 (C): 바라보는 블록 쪽으로 날아감 */
public class Grapple extends Ability {
    public Grapple() {
        super("hook", "갈고리", Grade.C, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 40, 0,
                "바라보는 블록(최대 30칸) 쪽으로 자신을 끌어당김", "낙하 피해 50% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location eye = p.getEyeLocation();
        RayTraceResult r = p.getWorld().rayTraceBlocks(eye, eye.getDirection(), 30, FluidCollisionMode.NEVER, true);
        if (r == null) return fail(p, "30칸 안에 바라보는 블록이 없어요");
        Vector d = r.getHitPosition().subtract(eye.toVector());
        double len = d.length();
        if (len < 0.1) return fail(p, "너무 가까워요");
        for (double i = 1; i < len; i += 0.7)
            p.getWorld().spawnParticle(Particle.CRIT, eye.clone().add(d.clone().normalize().multiply(i)), 1, 0, 0, 0, 0);
        p.setVelocity(d.normalize().multiply(Math.min(2.4, 0.5 + len * 0.09)).add(new Vector(0, 0.3, 0)));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1f, 0.7f);
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * 0.5);
    }
}
