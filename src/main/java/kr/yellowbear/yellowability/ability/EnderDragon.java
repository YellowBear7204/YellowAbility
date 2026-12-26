package kr.yellowbear.yellowability.ability;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.DragonFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 엔더 드래곤 (GOD, 1.5.0): 철괴 우클릭 = 8초 비행 (부딪힌 적 피해 5 + 밀려남, 같은 적 1초에 한 번),
 * 금괴 우클릭 = 드래곤 화염구 (40칸, 맞은 곳 4칸에 5초 숨결, 1초마다 피해 2 갑옷 무시). 패시브: 최대 체력 +6, 낙하 피해 없음, 처치하면 체력 5 회복
 */
public class EnderDragon extends Ability {
    static final int FLY = 8, FLY_COOL = 70, BALL_COOL = 45, BREATH = 5, RANGE = 40;
    static final double RAM = 5, BREATH_HURT = 2, BREATH_R = 4, HP = 6, KILL_HEAL = 5;
    static final String HEALTH = "enderdragon_health";
    private final Map<UUID, Map<UUID, Long>> rammed = new HashMap<>();

    public EnderDragon() {
        super("enderdragon", "엔더 드래곤", Grade.GOD, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, FLY_COOL, FLY,
                "철괴 우클릭: 하늘을 날 수 있음 (" + FLY + "초 동안)\n- 부딪힌 적: 피해 5 + 밀려남 (같은 적은 1초에 한 번)\n금괴 우클릭: 드래곤 화염구를 쏨 (최대 " + RANGE + "칸)\n- 맞은 곳 4칸에 숨결이 남음 (" + BREATH + "초 동안)\n- 숨결 안의 적: 1초마다 피해 2 (갑옷 무시)\n- 두 기술은 쿨타임을 따로 씀",
                "최대 체력 +6\n- 낙하 피해를 받지 않음\n- 적을 처치하면 체력 5 회복");
    }

    @Override public String usage() { return "철괴 우클릭 / 금괴 우클릭"; }
    @Override public int goldCooldown() { return BALL_COOL; }
    @Override public int goldDuration() { return BREATH; }

    @Override
    public void onGain(Player p) { Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, HEALTH, HP, AttributeModifier.Operation.ADD_NUMBER); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, FLY);
        p.setAllowFlight(true);
        p.setVelocity(p.getVelocity().setY(0.6));
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (p.isOnline() && !p.isDead() && active(p)) p.setFlying(true); }, 3L);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 1.5f, 0.8f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.8f, 1.2f);
        Map<UUID, Long> mine = rammed.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
        mine.clear();
        repeat(p, 2, FLY * 10, i -> {
            if (!active(p)) return false;
            if (i % 5 == 0) p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 0.6f, 1f);
            p.getWorld().spawnParticle(Particle.DRAGON_BREATH, p.getLocation().add(0, 0.5, 0), 4, 0.3, 0.2, 0.3, 0.01);
            long now = System.currentTimeMillis();
            Vector push = p.getVelocity().clone().setY(0);
            if (push.lengthSquared() < 0.01) push = p.getLocation().getDirection().setY(0);
            push = push.normalize().multiply(1.2).setY(0.45);
            for (LivingEntity t : enemies(p, p.getLocation().add(0, 0.9, 0), 1.6)) {
                Long last = mine.get(t.getUniqueId());
                if (last != null && now - last < 1000) continue;
                mine.put(t.getUniqueId(), now);
                if (hurt(p, t, RAM)) {
                    shove(p, t, push);
                    t.getWorld().playSound(t.getLocation(), Sound.ENTITY_ENDER_DRAGON_HURT, 0.8f, 1.2f);
                }
            }
            return true;
        });
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), () -> land(p), FLY * 20L);
        return true;
    }

    /** 비행 해제 (창작·관전 모드는 그대로) */
    static void land(Player p) {
        if (!p.isOnline()) return;
        GameMode m = p.getGameMode();
        if (m == GameMode.CREATIVE || m == GameMode.SPECTATOR) return;
        p.setFlying(false);
        p.setAllowFlight(false);
        p.setFallDistance(0);
    }

    @Override
    public boolean useGold(Player p) {
        Location eye = p.getEyeLocation();
        DragonFireball f = ownShot(p, p.launchProjectile(DragonFireball.class, eye.getDirection().multiply(1.2)));
        f.setDirection(eye.getDirection());
        f.setVelocity(eye.getDirection().multiply(1.2));
        f.setIsIncendiary(false);
        f.setYield(0);
        Location from = eye.clone();
        p.getWorld().playSound(eye, Sound.ENTITY_ENDER_DRAGON_SHOOT, 1.2f, 1f);
        repeat(p, 2, 200, i -> { // 1.6.3: 주인이 죽거나 능력을 잃어도 남지 않게 (onStop)
            if (!f.isValid()) return false;
            if (f.getLocation().distanceSquared(from) > RANGE * RANGE || !f.getWorld().getWorldBorder().isInside(f.getLocation())) { f.remove(); return false; }
            return true;
        }, f::remove);
        return true;
    }

    @Override
    public void onLand(Player p, Projectile pr, ProjectileHitEvent e) {
        if (!(pr instanceof DragonFireball)) return;
        if (e.getHitEntity() != null && !hostile(p, e.getHitEntity())) { e.setCancelled(true); pr.setMetadata("ya_skill", new org.bukkit.metadata.FixedMetadataValue(plugin(), id)); return; } // 나·아군은 지나감
        e.setCancelled(true); // 마크의 숨결 구름 대신 능력이 직접
        Location at = landedAt(pr, e);
        pr.remove();
        at.getWorld().playSound(at, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 1.2f, 1f);
        repeat(p, 5, BREATH * 4, i -> {
            at.getWorld().spawnParticle(Particle.DRAGON_BREATH, at, 60, BREATH_R * 0.6, 0.4, BREATH_R * 0.6, 0.01);
            if (i % 4 == 0) for (LivingEntity t : enemies(p, at, BREATH_R)) if (Math.abs(t.getLocation().getY() - at.getY()) <= 3) hurtPierce(p, t, BREATH_HURT);
            return true;
        });
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setCancelled(true); }

    @Override
    public void onKill(Player p, Player victim) { heal(p, KILL_HEAL); }

    @Override
    public void reset(Player p) {
        deactivate(p);
        land(p);
        rammed.remove(p.getUniqueId());
        Attrs.remove(p, Attribute.GENERIC_MAX_HEALTH, HEALTH);
    }
}
