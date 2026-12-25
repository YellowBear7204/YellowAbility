package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.WitherSkull;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Set;

/**
 * 위더 (L, 1.5.0): 철괴 좌클릭 = 위더 해골 3발 (40칸, 한 발마다 피해 5 + 시듦 II 5초),
 * 철괴 우클릭 = 1.5초 동안 힘을 모은 뒤 폭발 (6칸, 피해 12 + 밀려남, 모으는 동안 못 움직이고 피해 없음, 블록은 경기 후 복원). 두 기술은 쿨타임 45초를 함께 씀.
 * 패시브: 체력이 절반 이하면 투사체 피해 없음, 시듦에 걸리지 않음
 */
public class Wither extends Ability {
    static final int RANGE = 40, CHARGE_TICKS = 30;
    static final double SKULL = 5, BLAST = 12, BLAST_R = 6;

    public Wither() {
        super("wither", "위더", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 45, 0,
                "철괴 좌클릭: 위더 해골 3발을 쏨 (최대 " + RANGE + "칸)\n- 맞은 적: 한 발마다 피해 5 + 시듦 II 5초\n철괴 우클릭: 힘을 모아 폭발함 (6칸)\n- 1.5초 동안 못 움직이는 대신 피해를 받지 않음\n- 맞은 적: 피해 12 + 밀려남\n- 두 기술은 쿨타임을 함께 씀\n- 부서진 블록은 경기 후 복원",
                "체력이 절반 이하면 투사체 피해를 받지 않음\n- 시듦에 걸리지 않음");
    }

    @Override public boolean triggers(Trigger how) { return how == Trigger.RIGHT_CLICK || how == Trigger.LEFT_CLICK || how == Trigger.HIT; }
    @Override public String usage() { return "철괴 좌클릭 / 철괴 우클릭"; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Trigger how = usedBy();
        if (how == Trigger.LEFT_CLICK || how == Trigger.HIT) { skulls(p); return true; }
        return charge(p);
    }

    private void skulls(Player p) {
        repeat(p, 5, 3, i -> {
            Location eye = p.getEyeLocation();
            Vector dir = eye.getDirection();
            WitherSkull s = ownShot(p, p.launchProjectile(WitherSkull.class, dir.clone().multiply(1.3)));
            s.setDirection(dir);
            s.setVelocity(dir.clone().multiply(1.3));
            s.setYield(0);
            s.setIsIncendiary(false);
            Location from = eye.clone();
            p.getWorld().playSound(eye, Sound.ENTITY_WITHER_SHOOT, 1f, 1f);
            repeat(p, 2, 200, k -> {
                if (!s.isValid()) return false;
                if (s.getLocation().distanceSquared(from) > RANGE * RANGE || !s.getWorld().getWorldBorder().isInside(s.getLocation())) { s.remove(); return false; }
                return true;
            });
            return true;
        });
    }

    @Override
    public void onLand(Player p, Projectile pr, ProjectileHitEvent e) {
        if (!(pr instanceof WitherSkull)) return;
        e.setCancelled(true);
        if (e.getHitEntity() != null && !hostile(p, e.getHitEntity())) { pr.setMetadata("ya_skill", new org.bukkit.metadata.FixedMetadataValue(plugin(), id)); return; } // 나·아군은 지나감
        Location at = landedAt(pr, e);
        pr.remove();
        at.getWorld().spawnParticle(Particle.SMOKE, at, 20, 0.3, 0.3, 0.3, 0.02);
        at.getWorld().playSound(at, Sound.ENTITY_WITHER_BREAK_BLOCK, 0.6f, 1.4f);
        if (e.getHitEntity() instanceof LivingEntity t) { if (hurt(p, t, SKULL)) effect(t, PotionEffectType.WITHER, 5, 2); return; }
        for (LivingEntity t : enemies(p, at, 1.5)) if (hurt(p, t, SKULL)) effect(t, PotionEffectType.WITHER, 5, 2); // 발밑·벽에 맞아도 바로 옆이면
    }

    private boolean charge(Player p) {
        activate(p, CHARGE_TICKS / 20.0);
        Location stay = p.getLocation();
        p.getWorld().playSound(stay, Sound.ENTITY_WITHER_AMBIENT, 1.5f, 0.6f);
        repeat(p, 1, CHARGE_TICKS + 1, i -> {
            if (i < CHARGE_TICKS) {
                p.setVelocity(new Vector(0, Math.min(0, p.getVelocity().getY()), 0));
                if (p.getLocation().distanceSquared(stay) > 0.04) { Location back = stay.clone(); back.setYaw(p.getLocation().getYaw()); back.setPitch(p.getLocation().getPitch()); p.teleport(back); }
                if (i % 4 == 0) p.getWorld().spawnParticle(Particle.SMOKE, p.getLocation().add(0, 1, 0), 15, 0.5, 0.8, 0.5, 0.02);
                return true;
            }
            deactivate(p);
            Location at = p.getLocation();
            MeteorFire.blast(at, 3f);
            at.getWorld().playSound(at, Sound.ENTITY_WITHER_SPAWN, 1.2f, 1.2f);
            at.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, at, 1);
            for (LivingEntity t : enemies(p, at, BLAST_R)) {
                if (!hurtExplosion(p, t, BLAST)) continue;
                Vector away = t.getLocation().toVector().subtract(at.toVector()).setY(0);
                if (away.lengthSquared() < 0.01) away = new Vector(1, 0, 0);
                shove(p, t, away.normalize().multiply(1.4).setY(0.5));
            }
            return false;
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (active(p)) { e.setCancelled(true); vanish(e); return; } // 힘을 모으는 동안 피해 없음
        if (e instanceof EntityDamageByEntityEvent h && h.getDamager() instanceof Projectile && p.getHealth() <= maxHealth(p) / 2) { e.setCancelled(true); vanish(e); }
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.WITHER); }

    @Override
    public void reset(Player p) { deactivate(p); }
}
