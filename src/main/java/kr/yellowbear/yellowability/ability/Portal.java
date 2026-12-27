package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 포탈 (A, 1.6.0): 철괴 우클릭 = 서 있는 곳에 입구, 다시 우클릭 = 서 있는 곳에 출구 (40칸 안). 20초 동안 누구나 양쪽으로 (한 사람은 2초에 1번) */
public class Portal extends Ability {
    static final int SEC = 20;
    static final long WAIT = 15_000;
    record Gate(Location at, long until) {}
    private final Map<UUID, Gate> open = new HashMap<>();

    public Portal() {
        super("portal", "포탈", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 45, SEC,
                "서 있는 곳에 입구, 15초 안에 다시 우클릭하면 서 있는 곳에 출구를 엶 (입구에서 2~40칸)\n- 20초 동안 누구나 양쪽으로 오갈 수 있음\n- 한 사람은 2초에 1번만 통과\n- 15초 안에 출구를 열지 않으면 입구가 사라짐 (쿨타임은 돎)",
                null);
    }

    @Override
    public String usage() { return "철괴 우클릭 (입구) → 다시 우클릭 (출구)"; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        open.put(p.getUniqueId(), new Gate(p.getLocation().clone(), System.currentTimeMillis() + WAIT));
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_END_PORTAL_FRAME_FILL, 1.5f, 1f);
        Msg.bar(p, "§d입구를 열었어요. 15초 안에 다른 곳에서 다시 우클릭하면 출구가 열려요");
        repeat(p, 5, (int) (WAIT / 250), i -> {
            Gate g = open.get(p.getUniqueId());
            if (g == null || g.until() < System.currentTimeMillis()) { open.remove(p.getUniqueId()); return false; }
            g.at().getWorld().spawnParticle(Particle.PORTAL, g.at().clone().add(0, 1, 0), 15, 0.3, 0.6, 0.3, 0.3);
            return true;
        });
        return true;
    }

    @Override
    public boolean recast(Player p) {
        Gate g = open.remove(p.getUniqueId());
        if (g == null || g.until() < System.currentTimeMillis()) return false;
        Location a = g.at(), b = p.getLocation().clone();
        if (a.getWorld() != b.getWorld() || a.distanceSquared(b) > 40 * 40 || a.distanceSquared(b) < 4) {
            open.put(p.getUniqueId(), g);
            fail(p, "입구에서 2~40칸 떨어진 곳에서 출구를 열어 주세요");
            return true;
        }
        activate(p, SEC);
        b.getWorld().playSound(b, Sound.BLOCK_END_PORTAL_SPAWN, 1f, 1.6f);
        Map<UUID, Long> passed = new HashMap<>();
        repeat(p, 2, SEC * 10, i -> {
            long now = System.currentTimeMillis();
            for (Location[] pair : new Location[][]{{a, b}, {b, a}}) {
                Location from = pair[0], to = pair[1];
                from.getWorld().spawnParticle(Particle.PORTAL, from.clone().add(0, 1, 0), 8, 0.3, 0.6, 0.3, 0.3);
                for (var e : from.getWorld().getNearbyEntities(from.clone().add(0, 1, 0), 0.8, 1.2, 0.8)) {
                    if (!(e instanceof LivingEntity l) || e instanceof org.bukkit.entity.ArmorStand) continue;
                    if (l instanceof Player q && (q.getGameMode() == org.bukkit.GameMode.SPECTATOR || spared(p, q))) continue; // 1.6.6: 써 보는 중이면 나만 통과
                    if (now - passed.getOrDefault(l.getUniqueId(), 0L) < 2000) continue;
                    passed.put(l.getUniqueId(), now);
                    Location dst = to.clone(); dst.setYaw(l.getLocation().getYaw()); dst.setPitch(l.getLocation().getPitch());
                    Fx.move(l, Fx.free(dst));
                    l.getWorld().playSound(dst, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
                }
            }
            return active(p);
        });
        return true;
    }

    @Override
    public void reset(Player p) { open.remove(p.getUniqueId()); deactivate(p); }
}
