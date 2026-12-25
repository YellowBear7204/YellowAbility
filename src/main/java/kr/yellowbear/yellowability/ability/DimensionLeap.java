package kr.yellowbear.yellowability.ability;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;

/** 차원 도약 (L): 바라보는 곳으로 순간이동하며 공격 */
public class DimensionLeap extends Ability {
    public DimensionLeap() {
        super("dimensionleap", "차원 도약", Grade.SS, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 45, 0,
                "바라보는 블록으로 순간이동 (최대 50칸)\n- 도착 후 4칸 안의 적: 피해 8 + 실명 I 2초\n- 설 자리가 없으면 쓸 수 없음", "낙하 피해 70% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        RayTraceResult r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 50, FluidCollisionMode.NEVER, true);
        if (r == null || r.getHitBlock() == null) return fail(p, "50칸 안에 바라보는 블록이 없어요");
        Location to = spot(r.getHitBlock().getRelative(r.getHitBlockFace()));
        if (to == null) return fail(p, "그곳에는 설 자리가 없어요");
        to.setYaw(p.getLocation().getYaw());
        to.setPitch(p.getLocation().getPitch());
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.1);
        p.teleport(to);
        p.setFallDistance(0);
        to.getWorld().playSound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.7f);
        for (LivingEntity t : enemies(p, 4)) if (hurt(p, t, 8)) effect(t, PotionEffectType.BLINDNESS, 2, 1);
        return true;
    }

    /** b 또는 그 위 3칸 안에서 몸이 들어가고 자기장 안인 자리 */
    private static Location spot(Block b) {
        for (int i = -1; i <= 3; i++) {
            Block f = b.getRelative(0, i, 0);
            Location l = f.getLocation().add(0.5, 0, 0.5);
            if (free(f) && free(f.getRelative(0, 1, 0)) && (i >= 0 || f.getRelative(0, -1, 0).getType().isSolid())
                    && b.getWorld().getWorldBorder().isInside(l) && f.getY() > b.getWorld().getMinHeight()) return l;
        }
        return null;
    }

    private static boolean free(Block b) { return b.isPassable() && !b.isLiquid() && b.getType() != Material.FIRE; }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * 0.3);
    }
}
