package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

/** 케찰코아틀 (L, 1.6.0): 철괴 우클릭 = 바람을 타고 바라보는 방향으로 20칸 날아감, 지나는 길의 적 모두 피해 6 + 위로 띄움. 패시브: 낙하 피해 없음 */
public class Quetzalcoatl extends Ability {
    static final double DIST = 20, STEP = 2;

    public Quetzalcoatl() {
        super("quetzalcoatl", "케찰코아틀", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 45, 0,
                "바람을 타고 바라보는 방향으로 20칸을 날아감\n- 지나는 길의 적 모두 피해 6 + 위로 띄움",
                "낙하 피해 없음");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Vector dir = p.getEyeLocation().getDirection().normalize();
        Set<LivingEntity> done = new HashSet<>();
        double[] gone = {0};
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 1.5f, 0.8f);
        repeat(p, 1, (int) (DIST / STEP) + 1, i -> {
            Location now = p.getLocation();
            Location next = now.clone().add(dir.clone().multiply(STEP));
            if (!next.getBlock().isPassable()) { // 1.6.0: 거의 수평으로 날 때 발이 땅에 걸려 바로 멈추던 것: 한 칸 위로 타고 넘음
                Location up = next.clone(); up.setY(Math.floor(next.getY()) + 1);
                if (up.getY() - now.getY() <= 1.01 && up.getBlock().isPassable()) next = up;
            }
            if (gone[0] >= DIST || !next.getBlock().isPassable() || !next.clone().add(0, 1, 0).getBlock().isPassable() || !p.getWorld().getWorldBorder().isInside(next)) { p.setVelocity(dir.clone().multiply(0.3)); return false; }
            next.setYaw(now.getYaw()); next.setPitch(now.getPitch());
            p.teleport(next);
            p.setFallDistance(0);
            gone[0] += STEP;
            p.getWorld().spawnParticle(Particle.GUST, next.clone().add(0, 1, 0), 1);
            for (LivingEntity t : enemies(p, 2.2)) if (done.add(t) && hurt(p, t, 6)) shove(p, t, new Vector(0, 0.9, 0));
            return true;
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setCancelled(true); }
}
