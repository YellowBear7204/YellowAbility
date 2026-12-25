package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.UUID;

/**
 * 가스트 (SS, 1.5.0): 철괴 우클릭 = 커다란 화염구 (50칸, 맞은 곳 4칸 안의 적 피해 9 + 불 3초, 블록은 경기 후 복원).
 * 적이 화염구를 때리면 마크처럼 그 적이 바라보는 쪽으로 다시 날아감 (그때부터는 때린 사람의 화염구: 그 사람의 적에게 피해).
 * 패시브: 불 피해 50% 감소, 떨어질 때 느린 낙하 (웅크리면 꺼짐)
 */
public class Ghast extends Ability {
    static final int RANGE = 50;
    static final double HURT = 9, R = 4;
    static final String TAG = "ya_ghast", OWNER = "ya_ghast_owner";
    private static boolean listening;

    public Ghast() {
        super("ghast", "가스트", Grade.SS, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "커다란 화염구를 쏨 (최대 " + RANGE + "칸)\n- 맞은 곳 4칸 안의 적: 피해 9 + 불 3초\n- 적이 화염구를 때리면 그 적이 바라보는 쪽으로 다시 날아감\n- 부서진 블록은 경기 후 복원",
                "불 피해 50% 감소\n- 떨어질 때 느린 낙하 (웅크리면 꺼짐)");
    }

    @Override
    public void onGain(Player p) {
        if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Hit(), plugin()); }
        tick(2, this::glide);
    }

    /** 떨어지는 중이면 느린 낙하 (웅크리거나 땅·물·비행이면 없앰) */
    private void glide(Player p) {
        boolean fall = !p.isSneaking() && !p.isOnGround() && !p.isFlying() && !inWater(p) && p.getVelocity().getY() < -0.15 && !p.isGliding();
        PotionEffect now = p.getPotionEffect(PotionEffectType.SLOW_FALLING);
        if (fall) { if (now == null || now.getDuration() < 6) p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 10, 0, true, false, false)); }
        else if (p.isSneaking() && now != null && now.getDuration() <= 10) p.removePotionEffect(PotionEffectType.SLOW_FALLING);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        LargeFireball f = track(p, p.launchProjectile(LargeFireball.class, dir.clone().multiply(1.1)));
        f.setDirection(dir);
        f.setVelocity(dir.clone().multiply(1.1));
        f.setYield(0);
        f.setIsIncendiary(false);
        f.addScoreboardTag(TAG);
        f.setMetadata(OWNER, new org.bukkit.metadata.FixedMetadataValue(plugin(), p.getUniqueId().toString()));
        p.getWorld().playSound(eye, Sound.ENTITY_GHAST_WARN, 1.2f, 1f);
        p.getWorld().playSound(eye, Sound.ENTITY_GHAST_SHOOT, 1.2f, 1f);
        Location[] from = {eye.clone()};
        Object[] by = {p};
        org.bukkit.scheduler.BukkitTask[] t = new org.bukkit.scheduler.BukkitTask[1];
        int[] n = {0};
        t[0] = Bukkit.getScheduler().runTaskTimer(plugin(), () -> {
            if (!f.isValid() || ++n[0] > 400) { f.remove(); t[0].cancel(); return; }
            if (f.getShooter() != by[0]) { by[0] = f.getShooter(); from[0] = f.getLocation(); } // 되받아치면 거기서부터 다시 50칸
            if (f.getLocation().distanceSquared(from[0]) > RANGE * RANGE || !f.getWorld().getWorldBorder().isInside(f.getLocation())) { f.remove(); t[0].cancel(); }
        }, 2L, 2L);
        return true;
    }

    /** 화염구를 지금 쏜 사람 (되받아친 사람이면 그 사람, 아니면 처음 쏜 가스트) */
    private static Player shooter(LargeFireball f) {
        if (f.getShooter() instanceof Player q) return q;
        if (!f.hasMetadata(OWNER)) return null;
        return Bukkit.getPlayer(UUID.fromString(f.getMetadata(OWNER).get(0).asString()));
    }

    final class Hit implements Listener {
        /** 적이 화염구를 치면 서버가 방향만 바꾸고 쏜 사람은 그대로 두므로, 친 사람을 쏜 사람으로 바꿈 (피해·지나가기·처치 기록이 친 사람 기준) */
        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onPunch(EntityDamageByEntityEvent e) {
            if (!(e.getEntity() instanceof LargeFireball f) || !f.getScoreboardTags().contains(TAG)) return;
            org.bukkit.entity.Entity d = e.getDamager();
            if (d instanceof org.bukkit.entity.Projectile pj && pj.getShooter() instanceof Player q2) d = q2;
            if (!(d instanceof Player q) || q.getGameMode() == org.bukkit.GameMode.SPECTATOR) return;
            f.setShooter(q);
            Bukkit.getScheduler().runTask(plugin(), () -> { if (f.isValid()) f.setShooter(q); });
        }

        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onHit(ProjectileHitEvent e) {
            if (!(e.getEntity() instanceof LargeFireball f) || !f.getScoreboardTags().contains(TAG)) return;
            Player p = shooter(f);
            e.setCancelled(true); // 마크 폭발·직접 피해 대신 능력이 직접
            if (p == null) { f.remove(); return; }
            if (e.getHitEntity() != null && (e.getHitEntity() == p || !hostile(p, e.getHitEntity()))) return; // 쏜 사람·그 아군은 지나감
            Location at = f.getLocation();
            f.remove();
            MeteorFire.blast(at, 2f);
            at.getWorld().spawnParticle(Particle.EXPLOSION, at, 3, 1, 1, 1, 0);
            at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 1f);
            for (LivingEntity t : enemies(p, at, R)) if (hurtExplosion(p, t, HURT)) t.setFireTicks(Math.max(t.getFireTicks(), 60));
        }
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) {
            case FIRE, FIRE_TICK, LAVA, HOT_FLOOR, CAMPFIRE -> e.setDamage(e.getDamage() * 0.5);
            default -> {}
        }
    }

    @Override
    public void reset(Player p) { p.removePotionEffect(PotionEffectType.SLOW_FALLING); }
}
