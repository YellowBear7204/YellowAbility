package kr.yellowbear.yellowability.ability;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

/** 되감기 (A): 5초 전 상태로 */
public class Rewinder extends Ability {
    public Rewinder() {
        super("rewind", "되감기", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 40, 0,
                "5초 전에 있던 자리로 돌아감\n- 그때 체력이 더 많았으면 그 체력으로", null);
    }

    private record Spot(Location at, double health) {}
    private final Map<UUID, ArrayDeque<Spot>> past = new HashMap<>();
    private final Map<UUID, Integer> deaths = new HashMap<>();

    @Override
    public void onSecond(Player p, long sec) {
        ArrayDeque<Spot> q = past.computeIfAbsent(p.getUniqueId(), k -> new ArrayDeque<>());
        Integer d = p.getStatistic(org.bukkit.Statistic.DEATHS); // 1.6.3: 죽었다 되살아나면 죽기 전 자리·체력으로 되감지 않게 기록을 비움
        if (!d.equals(deaths.put(p.getUniqueId(), d))) q.clear();
        q.addLast(new Spot(p.getLocation(), p.getHealth()));
        while (q.size() > 6) q.removeFirst();
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        ArrayDeque<Spot> q = past.get(p.getUniqueId());
        if (q == null || q.size() < 6 || q.getFirst().at().getWorld() != p.getWorld()) return fail(p, "아직 되감을 수 없어요 (5초가 지나야 해요)");
        Spot s = q.getFirst();
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 80, 0.4, 0.8, 0.4, 0.1);
        p.teleport(Fx.free(s.at())); // 1.6.2: 그사이 블록이 생겼으면 가까운 빈자리로
        p.setFallDistance(0);
        if (s.health() > p.getHealth() && !Fx.noHeal(p)) p.setHealth(Math.min(maxHealth(p), s.health()));
        p.getWorld().playSound(s.at(), Sound.BLOCK_BEACON_DEACTIVATE, 1f, 1.8f);
        q.clear();
        return true;
    }

    @Override
    public void forget(UUID u) { super.forget(u); past.remove(u); }
}
