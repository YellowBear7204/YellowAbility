package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

/**
 * 마스터 이 (SS, 1.2.0): 바라보는 적 뒤로 순간이동하며 0.5초마다 피해, 1초마다 주변의 아직 안 때린 적으로 옮겨 감.
 * 지속이 끝나면 처음 적 뒤로. 적을 죽이면 남은 쿨타임 80% 감소.
 */
public class MasterYi extends Ability {
    static final double RANGE = 12, HOP_RANGE = 4, DAMAGE = 4, BEHIND = 1.2, KILL_CUT = 0.8;
    /** 피해 간격(틱)과, 대상을 바꿔 보는 간격(피해 몇 번마다) */
    static final int HIT_TICKS = 10, HOP_EVERY = 2;

    public MasterYi() {
        super("masteryi", "마스터 이", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 45, 2,
                "바라보는 방향(" + (int) RANGE + "칸)의 적의 뒤로 이동해 0.5초마다 그 적에게 피해 " + (int) DAMAGE + ". 1초마다 지금 적 주변 " + (int) HOP_RANGE
                        + "칸에 아직 피해를 입히지 않은 다른 적이 있으면 가장 가까운 적의 뒤로 옮겨 가 공격하고, 없으면 처음 적에게 돌아가 남은 지속시간 동안 공격. 지속시간이 끝나면 처음 적의 뒤로 이동",
                "적을 죽이면 남은 쿨타임 " + (int) (KILL_CUT * 100) + "% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity first = aim(p, target, RANGE);
        if (first == null) return fail(p, (int) RANGE + "칸 안에 바라보는 적이 없어요");
        activate(p, duration());
        Set<LivingEntity> done = new HashSet<>();
        LivingEntity[] cur = {first};
        int hits = duration() * 20 / HIT_TICKS; // 2초 → 0, 0.5, 1.0, 1.5초에 4번
        repeat(p, HIT_TICKS, hits + 1, i -> {
            if (i == hits) { // 지속 끝: 처음 적 뒤로
                if (alive(p, first)) blink(p, first);
                deactivate(p);
                return false;
            }
            if (i > 0 && i % HOP_EVERY == 0) { // 1초마다 대상 바꾸기
                LivingEntity next = nearestNew(p, cur[0], done);
                cur[0] = next != null ? next : first;
            }
            if (!alive(p, cur[0])) { // 지금 적이 죽었으면 처음 적, 그것도 없으면 주변의 새 적
                LivingEntity next = alive(p, first) ? first : nearestNew(p, cur[0], done);
                if (next == null) { deactivate(p); return false; }
                cur[0] = next;
            }
            blink(p, cur[0]);
            hurt(p, cur[0], DAMAGE);
            done.add(cur[0]);
            p.getWorld().spawnParticle(Particle.SWEEP_ATTACK, cur[0].getLocation().add(0, 1, 0), 2, 0.3, 0.3, 0.3, 0);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1.6f);
            return true;
        });
        return true;
    }

    private boolean alive(Player p, LivingEntity t) { return t != null && t.isValid() && !t.isDead() && t.getWorld() == p.getWorld() && hostile(p, t); }

    /** t 주변 HOP_RANGE 칸 안에서 아직 안 때린 가장 가까운 적 */
    private LivingEntity nearestNew(Player p, LivingEntity t, Set<LivingEntity> done) {
        Location c = t.getLocation();
        LivingEntity best = null;
        double near = Double.MAX_VALUE;
        for (LivingEntity e : enemies(p, c, HOP_RANGE)) {
            if (done.contains(e) || e == t) continue;
            double d = e.getLocation().distanceSquared(c);
            if (d < near) { near = d; best = e; }
        }
        return best;
    }

    /** t 의 등 뒤로 순간이동해 t 를 바라봄 (뒤가 막혀 있으면 t 자리로) */
    private void blink(Player p, LivingEntity t) {
        Location tl = t.getLocation();
        Vector back = tl.getDirection().setY(0);
        if (back.lengthSquared() < 1e-6) back = new Vector(0, 0, 1);
        Location to = tl.clone().subtract(back.normalize().multiply(BEHIND));
        Block feet = to.getBlock(), head = feet.getRelative(0, 1, 0);
        if (!feet.isPassable() || !head.isPassable()) to = tl.clone();
        to.setDirection(tl.toVector().subtract(to.toVector()).setY(0).lengthSquared() < 1e-6 ? tl.getDirection() : tl.toVector().subtract(to.toVector()));
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 1, 0), 6, 0.2, 0.4, 0.2, 0.02);
        p.setFallDistance(0);
        p.teleport(to);
    }

    @Override
    public void onKill(Player p, Player victim) {
        Bukkit.getScheduler().runTask(plugin(), () -> { // 기술 첫 타로 죽였을 때도 쿨타임이 정해진 뒤에 줄임
            if (!p.isOnline() || !plugin().abilities().has(p, this)) return;
            plugin().abilities().cutCooldown(p, KILL_CUT);
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.4f);
        });
    }
}
