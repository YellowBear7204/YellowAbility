package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 갈고리 (S, 1.6.0): 철괴 우클릭 = 바라보는 블록(30칸)에 갈고리를 걸고 날아감. 2번까지 모아 둠 (10초마다 1번 충전). 패시브: 낙하 피해 50% 감소 */
public class GrappleHook extends Ability {
    static final int MAX = 2;
    static final long CHARGE = 10_000;
    private final Map<UUID, Integer> charges = new HashMap<>();
    private final Map<UUID, Long> since = new HashMap<>();

    public GrappleHook() {
        super("grapplehook", "갈고리", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 1, 0,
                "바라보는 블록에 갈고리를 걸고 날아감 (최대 30칸)\n- 2번까지 모아 둘 수 있음 (10초마다 1번 충전)",
                "낙하 피해 50% 감소");
    }

    @Override
    public String cooldownText() { return "1초 (충전 10초)"; }

    int left(Player p) {
        UUID u = p.getUniqueId();
        int c = charges.getOrDefault(u, MAX);
        long now = System.currentTimeMillis();
        long s = since.getOrDefault(u, now);
        while (c < MAX && now - s >= CHARGE) { c++; s += CHARGE; }
        if (c >= MAX) s = now;
        charges.put(u, c); since.put(u, s);
        return c;
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        int c = left(p);
        if (c <= 0) return fail(p, "갈고리를 충전하는 중이에요 (" + (int) Math.ceil((CHARGE - (System.currentTimeMillis() - since.get(p.getUniqueId()))) / 1000.0) + "초)");
        var r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 30, org.bukkit.FluidCollisionMode.NEVER, true);
        if (r == null || r.getHitBlock() == null) return fail(p, "30칸 안의 블록을 바라봐 주세요");
        if (c == MAX) since.put(p.getUniqueId(), System.currentTimeMillis());
        charges.put(p.getUniqueId(), c - 1);
        Location hook = r.getHitPosition().toLocation(p.getWorld());
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_FISHING_BOBBER_THROW, 1.5f, 0.8f);
        Msg.bar(p, "§7갈고리 " + (c - 1) + "/" + MAX);
        repeat(p, 1, 40, i -> {
            Vector d = hook.toVector().subtract(p.getEyeLocation().toVector());
            if (d.lengthSquared() < 2.5 || !p.isOnline()) { p.setVelocity(p.getVelocity().multiply(0.3)); return false; }
            if (i % 2 == 0) for (double s = 0; s < d.length(); s += 1) p.getWorld().spawnParticle(Particle.CRIT, p.getEyeLocation().add(d.clone().normalize().multiply(s)), 1, 0, 0, 0, 0);
            p.setVelocity(d.normalize().multiply(1.4).add(new Vector(0, 0.08, 0)));
            p.setFallDistance(0);
            return true;
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * 0.5); }

    @Override
    public void reset(Player p) { charges.remove(p.getUniqueId()); since.remove(p.getUniqueId()); }
}
