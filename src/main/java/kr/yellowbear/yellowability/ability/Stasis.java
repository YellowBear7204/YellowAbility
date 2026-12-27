package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** 정지장 (SS, 1.6.0): 철괴 우클릭 = 바라보는 곳(20칸)에 반경 4칸 정지장 (4초). 안의 모든 플레이어(나 포함): 꼼짝 못 하지만 피해도 받지 않음 */
public class Stasis extends Ability {
    static final int RANGE = 20, SEC = 4;
    static final double R = 4;

    public Stasis() {
        super("stasis", "정지장", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 50, SEC,
                "바라보는 곳에 정지장을 만듦 (최대 " + RANGE + "칸, 반경 4칸, 4초 동안)\n- 안의 모든 플레이어: 꼼짝 못 하지만 피해도 받지 않음\n- 나도 안에 있으면 멈춤",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        var r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), RANGE, org.bukkit.FluidCollisionMode.NEVER, true);
        Location c = r != null ? r.getHitPosition().toLocation(p.getWorld()) : p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(RANGE));
        long end = System.currentTimeMillis() + SEC * 1000L;
        Set<UUID> done = new HashSet<>();
        c.getWorld().playSound(c, Sound.BLOCK_BEACON_ACTIVATE, 1.5f, 0.5f);
        // 내가 먼저 죽어도 정지장은 이미 걸린 사람에게 그대로 (Fx.hold 시간)
        repeat(p, 5, SEC * 4, i -> {
            double left = (end - System.currentTimeMillis()) / 1000.0;
            if (left <= 0.1) return false;
            for (int k = 0; k < 30; k++) { double a = Math.random() * Math.PI * 2, b = Math.acos(2 * Math.random() - 1); c.getWorld().spawnParticle(Particle.END_ROD, c.clone().add(R * Math.sin(b) * Math.cos(a), R * Math.cos(b), R * Math.sin(b) * Math.sin(a)), 1, 0, 0, 0, 0); }
            for (Player q : c.getWorld().getPlayers()) {
                if (q.getGameMode() == org.bukkit.GameMode.SPECTATOR || q.isDead() || done.contains(q.getUniqueId()) || q.getLocation().distanceSquared(c) > R * R) continue;
                if (plugin().game().running() && !plugin().game().isAlive(q)) continue;
                if ((q != p && plugin().game().invincible(q)) || spared(p, q)) continue; // 1.6.1: 무적 시간인 사람은 빠짐 (1.6.6: 써 보는 중이면 나만)
                done.add(q.getUniqueId());
                Fx.hold(q, left, true);
            }
            return true;
        });
        return true;
    }
}
