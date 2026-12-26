package kr.yellowbear.yellowability.ability;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.*;

/** 추적자 (C, 1.6.0, id tracker): 10칸 안의 적이 지나간 자리에 발자국 (3초, 나에게만, 투명한 적도) */
public class Footprints extends Ability {
    record Step(Location at, long t) {}
    private final Map<UUID, Deque<Step>> steps = new HashMap<>();
    private final Map<UUID, Location> last = new HashMap<>();
    private static final Particle.DustOptions INK = new Particle.DustOptions(Color.fromRGB(90, 60, 30), 0.9f);

    public Footprints() {
        super("tracker", "추적자", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "10칸 안의 적이 지나간 자리에 발자국이 보임\n- 발자국은 3초 동안 남고 나에게만 보임\n- 투명한 적의 발자국도 보임", SAME);
        Fx.onClear(() -> { steps.clear(); last.clear(); });
    }

    @Override
    public void onGain(Player p) {
        tick(5, q -> {
            if (!plugin().game().canUseAbility(q)) return;
            long now = System.currentTimeMillis();
            Deque<Step> d = steps.computeIfAbsent(q.getUniqueId(), k -> new ArrayDeque<>());
            for (LivingEntity t : enemies(q, 10)) {
                if (!(t instanceof Player) || !t.isOnGround()) continue;
                Location at = t.getLocation();
                Location pre = last.put(t.getUniqueId(), at.clone());
                if (pre != null && pre.getWorld() == at.getWorld() && pre.distanceSquared(at) > 0.36) d.addLast(new Step(at.clone().add(0, 0.05, 0), now));
            }
            while (!d.isEmpty() && now - d.peekFirst().t() > 3000) d.pollFirst();
            while (d.size() > 120) d.pollFirst();
            for (Step s : d) if (s.at().getWorld() == q.getWorld()) q.spawnParticle(Particle.DUST, s.at(), 2, 0.12, 0, 0.12, 0, INK);
        });
    }

    @Override
    public void reset(Player p) { steps.remove(p.getUniqueId()); }
}
