package kr.yellowbear.yellowability.ability;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 엔더맨 (SS, 1.5.0): 철괴 우클릭 = 바라보는 곳으로 순간이동 (25칸, 3초 안의 첫 근접 공격 추가 피해 5).
 * 패시브: 투사체에 맞을 때 50% 확률로 피하고 가까운 곳으로 순간이동, 나를 똑바로 바라보는 적에게 근접 피해 20% 증가, 물에 닿아 있으면 1초마다 피해 1
 */
public class Enderman extends Ability {
    static final int RANGE = 25;
    static final double BONUS = 5, DODGE = 0.5, STARE = 1.2;
    private final Map<UUID, Long> bonusUntil = new HashMap<>();

    public Enderman() {
        super("enderman", "엔더맨", Grade.SS, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 40, 0,
                "바라보는 곳으로 순간이동 (최대 " + RANGE + "칸)\n- 3초 안의 첫 근접 공격: 추가 피해 5\n- 설 자리가 없으면 쓸 수 없음",
                "투사체에 맞을 때 50% 확률로 피하고 가까운 곳으로 순간이동\n- 나를 똑바로 바라보는 적에게 근접 피해 20% 증가\n- 물에 닿아 있으면 1초마다 피해 1");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        RayTraceResult r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), RANGE, FluidCollisionMode.NEVER, true);
        if (r == null || r.getHitBlock() == null) return fail(p, RANGE + "칸 안에 바라보는 블록이 없어요");
        Location to = DimensionLeap.spot(r.getHitBlock().getRelative(r.getHitBlockFace()));
        if (to == null) return fail(p, "그곳에는 설 자리가 없어요");
        jump(p, to);
        bonusUntil.put(p.getUniqueId(), System.currentTimeMillis() + 3000);
        return true;
    }

    private static void jump(Player p, Location to) {
        to.setYaw(p.getLocation().getYaw());
        to.setPitch(p.getLocation().getPitch());
        p.getWorld().spawnParticle(Particle.PORTAL, p.getLocation().add(0, 1, 0), 50, 0.3, 0.8, 0.3, 0.4);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
        p.teleport(to);
        p.setFallDistance(0);
        to.getWorld().spawnParticle(Particle.PORTAL, to.clone().add(0, 1, 0), 50, 0.3, 0.8, 0.3, 0.4);
        to.getWorld().playSound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
    }

    @Override
    public void onGain(Player p) { tick(20, this::waterHurt); }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!melee(e) || !(e.getEntity() instanceof LivingEntity t)) return;
        Long until = bonusUntil.remove(p.getUniqueId());
        if (until != null && until > System.currentTimeMillis()) e.setDamage(e.getDamage() + BONUS);
        if (t instanceof Player q && stares(q, p)) e.setDamage(e.getDamage() * STARE);
    }

    /** q 가 p 의 머리 쪽을 똑바로 보고 있는지 (벽 너머는 아님) */
    static boolean stares(Player q, Player p) {
        Vector look = q.getEyeLocation().getDirection().normalize();
        Vector to = p.getEyeLocation().toVector().subtract(q.getEyeLocation().toVector());
        double d = to.length();
        if (d < 0.01) return false;
        return look.dot(to.multiply(1 / d)) > 0.97 && q.hasLineOfSight(p);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!(e instanceof EntityDamageByEntityEvent h) || !(h.getDamager() instanceof Projectile) || Math.random() >= DODGE) return;
        Location to = near(p);
        if (to == null) return;
        e.setCancelled(true);
        vanish(e);
        org.bukkit.Bukkit.getScheduler().runTask(plugin(), () -> { if (p.isOnline() && !p.isDead()) jump(p, to); });
    }

    /** 8칸 안의 설 수 있는 무작위 자리 */
    private static Location near(Player p) {
        Location c = p.getLocation();
        for (int k = 0; k < 24; k++) {
            int dx = (int) Math.round((Math.random() * 2 - 1) * 8), dz = (int) Math.round((Math.random() * 2 - 1) * 8);
            if (dx * dx + dz * dz < 9) continue;
            Block b = c.getBlock().getRelative(dx, 0, dz);
            for (int dy = 3; dy >= -4; dy--) {
                Block f = b.getRelative(0, dy, 0);
                if (!f.getRelative(0, -1, 0).getType().isSolid()) continue;
                Location l = DimensionLeap.spot(f);
                if (l != null && l.getBlockY() == f.getY()) return l;
            }
        }
        return null;
    }

    @Override
    public void reset(Player p) { bonusUntil.remove(p.getUniqueId()); }
}
