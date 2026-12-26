package kr.yellowbear.yellowability.ability;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

/** 야마타노오로치 (SS, 1.6.0): 철괴 우클릭 = 여덟 방향으로 독 숨결 (각 10칸), 맞은 적 피해 7 + 독 II 5초. 패시브: 독에 안 걸림 */
public class Orochi extends Ability {
    static final double LEN = 10;
    static final Particle.DustOptions GREEN = new Particle.DustOptions(Color.fromRGB(90, 170, 40), 1.6f);

    public Orochi() {
        super("orochi", "야마타노오로치", Grade.SS, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 45, 0,
                "여덟 방향으로 독 숨결을 뿜음 (각 10칸)\n- 맞은 적: 피해 7 + 독 II 5초",
                "독에 걸리지 않음");
    }

    @Override
    public java.util.Set<PotionEffectType> immune() { return java.util.Set.of(PotionEffectType.POISON); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location c = p.getLocation().add(0, 1, 0);
        Set<Entity> done = new HashSet<>();
        p.getWorld().playSound(c, Sound.ENTITY_ENDER_DRAGON_SHOOT, 1.5f, 0.6f);
        for (int k = 0; k < 8; k++) {
            double a = Math.toRadians(p.getLocation().getYaw()) + Math.PI * 2 * k / 8;
            Vector d = new Vector(-Math.sin(a), 0, Math.cos(a));
            for (double s = 0.5; s <= LEN; s += 0.5) {
                Location at = c.clone().add(d.clone().multiply(s));
                if (!at.getBlock().isPassable()) break;
                at.getWorld().spawnParticle(Particle.DUST, at, 2, 0.15, 0.15, 0.15, 0, GREEN);
                for (Entity e : at.getWorld().getNearbyEntities(at, 0.9, 1.2, 0.9))
                    if (e instanceof LivingEntity t && done.add(t) && hurt(p, t, 7)) effect(t, PotionEffectType.POISON, 5, 2);
            }
        }
        return true;
    }
}
