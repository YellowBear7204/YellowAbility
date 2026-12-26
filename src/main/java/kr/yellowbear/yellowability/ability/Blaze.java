package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.SmallFireball;
import org.bukkit.entity.Snowball;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.util.Vector;

/**
 * 블레이즈 (S, 1.5.0): 철괴 우클릭 = 3초 동안 작은 불덩이를 3발씩 3번 (30칸, 한 발마다 피해 2 + 불 3초), 쏘는 동안 바라보는 방향으로 날아감.
 * 패시브: 불·용암 피해 없음, 물에 닿아 있으면 1초마다 피해 1, 눈덩이에 맞으면 피해 3
 */
public class Blaze extends Ability {
    static final int RANGE = 30, SEC = 3;
    static final double HURT = 2, SNOW = 3;

    public Blaze() {
        super("blaze", "블레이즈", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, SEC,
                "작은 불덩이를 3발씩 3번 쏨 (최대 " + RANGE + "칸, " + SEC + "초 동안)\n- 맞은 적: 한 발마다 피해 2 + 불 3초\n- 쏘는 동안 바라보는 방향으로 날아감",
                "불·용암 피해를 받지 않음\n- 물에 닿아 있으면 1초마다 피해 1\n- 눈덩이에 맞으면 피해 3");
    }

    @Override
    public void onGain(Player p) { tick(20, this::waterHurt); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BLAZE_AMBIENT, 1.2f, 1f);
        repeat(p, 1, SEC * 20, i -> {
            // 바라보는 방향으로 천천히 날아감 (블레이즈처럼 떠서)
            Vector v = p.getLocation().getDirection().multiply(0.45);
            p.setVelocity(v.setY(Math.max(v.getY(), 0.02)));
            p.setFallDistance(0);
            if (i % 3 == 0) p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 1, 0), 4, 0.3, 0.5, 0.3, 0.01);
            int k = i % 20;
            if (k == 0 || k == 4 || k == 8) shoot(p);
            return true;
        });
        return true;
    }

    private void shoot(Player p) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        SmallFireball f = ownShot(p, p.launchProjectile(SmallFireball.class, dir.clone().multiply(1.4)));
        f.setDirection(dir);
        f.setVelocity(dir.clone().multiply(1.4));
        f.setIsIncendiary(false);
        f.setYield(0);
        Location from = eye.clone();
        p.getWorld().playSound(eye, Sound.ENTITY_BLAZE_SHOOT, 1f, 1f);
        repeat(p, 2, 100, k -> { // 1.6.3: 주인이 죽거나 능력을 잃어도 남지 않게 (onStop)
            if (!f.isValid()) return false;
            if (f.getLocation().distanceSquared(from) > RANGE * RANGE || !f.getWorld().getWorldBorder().isInside(f.getLocation())) { f.remove(); return false; }
            return true;
        }, f::remove);
    }

    @Override
    public void onLand(Player p, Projectile pr, ProjectileHitEvent e) {
        if (!(pr instanceof SmallFireball)) return;
        e.setCancelled(true); // 마크 불덩이는 블록에 불을 붙이므로 능력이 직접
        if (e.getHitEntity() != null && !hostile(p, e.getHitEntity())) { pr.setMetadata("ya_skill", new org.bukkit.metadata.FixedMetadataValue(plugin(), id)); return; }
        pr.getWorld().spawnParticle(Particle.FLAME, pr.getLocation(), 8, 0.2, 0.2, 0.2, 0.02);
        pr.remove();
        if (e.getHitEntity() instanceof LivingEntity t && hurt(p, t, HURT)) t.setFireTicks(Math.max(t.getFireTicks(), 60));
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) {
            case FIRE, FIRE_TICK, LAVA, HOT_FLOOR, CAMPFIRE -> { e.setCancelled(true); p.setFireTicks(0); return; }
            default -> {}
        }
        if (e instanceof EntityDamageByEntityEvent h && h.getDamager() instanceof Snowball) e.setDamage(SNOW);
    }

    @Override
    public void reset(Player p) { deactivate(p); }
}
