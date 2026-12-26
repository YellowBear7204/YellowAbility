package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

/** 발키리 (SS, 1.6.0): 철괴 우클릭 = 20칸 솟구친 뒤 바라보는 곳으로 내리꽂음, 떨어진 곳 5칸 안의 적 피해 9 + 위로 띄움. 패시브: 낙하 피해 없음 */
public class Valkyrie extends Ability {
    static final int UP = 20;
    static final double R = 5, HURT = 9;

    public Valkyrie() {
        super("valkyrie", "발키리", Grade.SS, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 40, 0,
                "20칸 솟구친 뒤 바라보는 곳으로 내리꽂음\n- 떨어진 곳 5칸 안의 적: 피해 9 + 위로 띄움",
                "낙하 피해 없음");
    }

    static boolean room(Location l) { return l.getBlock().isPassable() && l.clone().add(0, 1, 0).getBlock().isPassable() && l.getWorld().getWorldBorder().isInside(l); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PHANTOM_SWOOP, 1.5f, 0.8f);
        Vector[] dive = {null};
        double[] risen = {0};
        repeat(p, 1, 80, i -> {
            Location now = p.getLocation();
            p.setFallDistance(0);
            if (dive[0] == null) {
                Location up = now.clone().add(0, 2, 0);
                if (risen[0] < UP && room(up) && up.getY() < now.getWorld().getMaxHeight() - 2) { p.teleport(up); risen[0] += 2; p.getWorld().spawnParticle(Particle.CLOUD, now, 3, 0.2, 0.2, 0.2, 0); return true; }
                var r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 60, org.bukkit.FluidCollisionMode.ALWAYS, true);
                Vector to = r != null ? r.getHitPosition() : p.getLocation().toVector().add(p.getEyeLocation().getDirection().setY(0).multiply(5)).setY(now.getY() - UP - 5);
                Vector d = to.subtract(now.toVector());
                if (d.getY() > -1) d.setY(-Math.max(3, Math.abs(d.getY())));
                dive[0] = d.normalize().multiply(2.5);
                return true;
            }
            Location next = now.clone().add(dive[0]);
            if (!room(next) || p.isOnGround() || i >= 79) { land(p); return false; }
            next.setYaw(now.getYaw()); next.setPitch(now.getPitch());
            p.teleport(next);
            p.getWorld().spawnParticle(Particle.END_ROD, next, 2, 0.1, 0.1, 0.1, 0);
            return true;
        }, () -> setDown(p)); // 1.6.2: 날아오른 사이 능력을 잃으면(바뀜) 낙하 피해 없음도 사라지니, 그 자리 아래 땅에 내려 줌
        return true;
    }

    /** 공중이면 바로 아래 설 수 있는 곳으로 내려 주고 떨어진 거리를 없앰 */
    private static void setDown(Player p) {
        if (!p.isOnline() || p.isDead()) return;
        Location l = p.getLocation();
        org.bukkit.block.Block b = l.getBlock();
        int min = l.getWorld().getMinHeight();
        for (int i = 0; i < 80 && b.getY() > min && b.getRelative(0, -1, 0).isPassable(); i++) b = b.getRelative(0, -1, 0);
        if (b.getY() < l.getBlockY()) { Location to = b.getLocation().add(0.5, 0, 0.5); to.setYaw(l.getYaw()); to.setPitch(l.getPitch()); p.teleport(to); }
        p.setFallDistance(0);
        p.setVelocity(new Vector());
    }

    private void land(Player p) {
        p.setFallDistance(0);
        p.setVelocity(new Vector());
        Location c = p.getLocation();
        c.getWorld().spawnParticle(Particle.EXPLOSION, c, 3, 1, 0.2, 1, 0);
        c.getWorld().playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.2f);
        for (LivingEntity t : enemies(p, R)) if (hurt(p, t, HURT)) shove(p, t, new Vector(0, 0.8, 0));
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setCancelled(true); }
}
