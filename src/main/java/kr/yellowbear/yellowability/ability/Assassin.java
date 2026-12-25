package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

/** 암살자 (SS): 적의 등 뒤로 이동 */
public class Assassin extends Ability {
    public Assassin() {
        super("assassin", "암살자", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "바라보는 적의 등 뒤로 순간이동 (최대 15칸)\n- 3초 안의 다음 근접 공격: 피해 2배\n- 벽 너머의 적은 고를 수 없음", "등 뒤에서 때리면 피해 20% 증가\n- 2배 공격과는 겹치지 않음");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 15);
        if (t == null) return fail(p, "15칸 안에 바라보는 적이 없어요");
        Vector look = facing(t);
        Location to = null;
        for (double d : new double[]{1.3, 0.9, 0.4}) {
            Location l = t.getLocation().subtract(look.clone().multiply(d));
            if (l.getBlock().isPassable() && l.clone().add(0, 1, 0).getBlock().isPassable()) { to = l; break; }
        }
        if (to == null) to = t.getLocation();
        to.setDirection(look);
        p.getWorld().spawnParticle(Particle.LARGE_SMOKE, p.getLocation().add(0, 1, 0), 30, 0.3, 0.7, 0.3, 0.01);
        p.teleport(to);
        p.setFallDistance(0);
        p.playSound(to, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.7f, 0.6f);
        activate(p, 3);
        return true;
    }

    private static Vector facing(LivingEntity t) {
        double yaw = Math.toRadians(t.getLocation().getYaw());
        return new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (active(p)) {
            deactivate(p);
            e.setDamage(e.getDamage() * 2);
            e.getEntity().getWorld().spawnParticle(Particle.CRIT, e.getEntity().getLocation().add(0, 1, 0), 30, 0.3, 0.5, 0.3, 0.3);
            return;
        }
        if (!(e.getEntity() instanceof LivingEntity t)) return;
        Vector to = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
        if (to.lengthSquared() > 0.01 && to.normalize().dot(facing(t)) > 0.5) e.setDamage(e.getDamage() * 1.2);
    }
}
