package kr.yellowbear.yellowability.ability;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** 블랙홀 (L): 바라보는 곳에 적을 빨아들이는 구멍 */
public class BlackHole extends Ability {
    public BlackHole() {
        super("blackhole", "블랙홀", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 70, 5, // 1.3.2: 쿨 80 → 70
                "바라보는 곳(최대 25칸)에 블랙홀을 만들어, 5초 동안 반경 8칸 적을 빨아들이고 1초마다 피해 5 (블랙홀은 반지름 6칸 소용돌이로 보임)", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        RayTraceResult r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 25, FluidCollisionMode.NEVER, true);
        Location at = target != null ? target.getLocation().add(0, 1, 0)
                : r != null ? r.getHitPosition().toLocation(p.getWorld()).add(r.getHitBlockFace().getDirection())
                : p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(25));
        at.getWorld().playSound(at, Sound.BLOCK_PORTAL_TRIGGER, 0.7f, 1.6f);
        repeat(p, 5, duration() * 4, i -> {
            var w = at.getWorld();
            // 가운데 검은 구멍
            w.spawnParticle(Particle.SQUID_INK, at, 20, 0.4, 0.4, 0.4, 0.01);
            w.spawnParticle(Particle.PORTAL, at, 60, 0.6, 0.6, 0.6, 1.2);
            // 반지름 6칸까지 돌며 빨려 드는 원반 (나선 3줄)
            for (int arm = 0; arm < 3; arm++) for (int k = 0; k < 18; k++) {
                double rad = 0.6 + k * (5.4 / 17), a = arm * Math.PI * 2 / 3 + k * 0.35 - i * 0.25;
                Location q = at.clone().add(Math.cos(a) * rad, Math.sin(k + i) * 0.15, Math.sin(a) * rad);
                w.spawnParticle(k % 3 == 0 ? Particle.DRAGON_BREATH : Particle.SMOKE, q, 1, 0, 0, 0, 0);
            }
            // 6칸 둘레에서 가운데로 빨려 드는 입자
            for (int k = 0; k < 14; k++) {
                double a = Math.random() * Math.PI * 2, b = Math.acos(2 * Math.random() - 1);
                Vector dir = new Vector(Math.sin(b) * Math.cos(a), Math.cos(b), Math.sin(b) * Math.sin(a));
                w.spawnParticle(Particle.REVERSE_PORTAL, at.clone().add(dir.clone().multiply(6)), 0, -dir.getX(), -dir.getY(), -dir.getZ(), 0.5);
            }
            for (LivingEntity t : enemies(p, at, 8)) {
                if (i % 4 == 0) hurt(p, t, 5);
                Vector d = at.toVector().subtract(t.getLocation().toVector());
                if (d.length() > 1.2) t.setVelocity(d.normalize().multiply(0.45).setY(Math.max(0.1, Math.min(0.35, d.getY() * 0.45))));
            }
            return true;
        });
        return true;
    }
}
