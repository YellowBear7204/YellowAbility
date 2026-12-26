package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** 텐구 (S, 1.6.0): 철괴 우클릭 = 2초 동안 앞에서 날아오는 투사체를 쏜 사람에게 되돌려 보냄. 패시브: 공중에서 한 번 더 점프 */
public class Tengu extends Ability {
    static final int SEC = 2;
    /** 텐구가 비행 허용을 켜 둔 사람 (다른 능력의 비행과 안 섞이게) */
    static final Set<UUID> JUMP = new HashSet<>();
    private static boolean listening;

    public Tengu() {
        super("tengu", "텐구", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 20, SEC,
                "2초 동안 부채 바람으로 앞에서 날아오는 투사체를 쏜 사람에게 되돌려 보냄",
                "공중에서 한 번 더 점프");
    }

    @Override
    public void onGain(Player p) {
        if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Wind(), plugin()); }
        tick(2, q -> {
            if (q.getGameMode() != GameMode.SURVIVAL && q.getGameMode() != GameMode.ADVENTURE) return;
            if (q.isOnGround() && !q.getAllowFlight() && plugin().game().canUseAbility(q)) { q.setAllowFlight(true); JUMP.add(q.getUniqueId()); }
        });
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 1.5f, 1f);
        repeat(p, 2, SEC * 10, i -> { p.getWorld().spawnParticle(Particle.GUST, p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(1.2)), 1); return active(p); });
        return true;
    }

    static void off(Player p) {
        if (JUMP.remove(p.getUniqueId()) && p.getGameMode() != GameMode.CREATIVE && p.getGameMode() != GameMode.SPECTATOR) { p.setFlying(false); p.setAllowFlight(false); }
    }

    @Override
    public void reset(Player p) { deactivate(p); off(p); }

    final class Wind implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onFly(PlayerToggleFlightEvent e) {
            Player p = e.getPlayer();
            if (!JUMP.contains(p.getUniqueId()) || !e.isFlying()) return;
            e.setCancelled(true);
            off(p);
            if (!plugin().abilities().has(p, Tengu.this) || !plugin().game().canUseAbility(p)) return;
            Vector v = p.getLocation().getDirection().setY(0).multiply(0.4).setY(0.75);
            p.setVelocity(v);
            p.setFallDistance(0);
            p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 10, 0.3, 0.1, 0.3, 0.02);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1f, 1.4f);
        }

        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onHit(ProjectileHitEvent e) {
            if (!(e.getHitEntity() instanceof Player p) || !plugin().abilities().has(p, Tengu.this) || !active(p)) return;
            Projectile pr = e.getEntity();
            ProjectileSource src = pr.getShooter();
            if (src == p || behind(p, pr.getLocation().subtract(pr.getVelocity()))) return;
            e.setCancelled(true);
            Vector back;
            if (src instanceof LivingEntity s && s.isValid() && s.getWorld() == p.getWorld()) back = s.getEyeLocation().subtract(0, 0.4, 0).toVector().subtract(pr.getLocation().toVector()).normalize();
            else back = pr.getVelocity().multiply(-1).normalize();
            pr.setShooter(p);
            pr.setVelocity(back.multiply(Math.max(1.5, pr.getVelocity().length())));
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_DEFLECT, 1.5f, 1f);
        }
    }
}
