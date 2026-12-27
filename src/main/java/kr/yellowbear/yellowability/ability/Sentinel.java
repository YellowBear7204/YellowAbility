package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/** 파수꾼 (B, 1.6.0): 철괴 우클릭 = 서 있는 곳에 보이지 않는 감시 눈 (최대 2개, 90초). 15칸 안에 적이 들어오면 채팅 알림 + 그 적 발광 5초 */
public class Sentinel extends Ability {
    static final long LIFE = 90_000;
    static final class Eye { final Location at; final long until; final Set<UUID> inside = new HashSet<>(); Eye(Location a, long u) { at = a; until = u; } }
    private final Map<UUID, Deque<Eye>> eyes = new HashMap<>();

    public Sentinel() {
        super("sentinel", "파수꾼", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 20, 90,
                "서 있는 곳에 보이지 않는 감시 눈을 둠 (최대 2개, 90초)\n- 15칸 안에 적 플레이어가 들어오면 채팅 알림 + 그 적 발광 5초",
                null);
        Fx.onClear(eyes::clear);
    }

    @Override
    public void onGain(Player p) {
        tick(10, q -> {
            Deque<Eye> d = eyes.get(q.getUniqueId());
            if (d == null) return;
            long now = System.currentTimeMillis();
            d.removeIf(e -> e.until < now);
            int n = 0;
            for (Eye e : d) {
                n++;
                q.spawnParticle(Particle.END_ROD, e.at.clone().add(0, 1, 0), 1, 0, 0, 0, 0);
                for (LivingEntity t : enemies(q, e.at, 15)) {
                    if (!(t instanceof Player) || !e.inside.add(t.getUniqueId())) continue;
                    Msg.send(q, "§e감시 눈 " + n + ": §f" + t.getName() + "§e이(가) 들어왔어요");
                    q.playSound(q.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.6f);
                    effect(t, PotionEffectType.GLOWING, 5, 1);
                }
                e.inside.removeIf(u -> { var t = org.bukkit.Bukkit.getPlayer(u); return t == null || t.getWorld() != e.at.getWorld() || t.getLocation().distanceSquared(e.at) > 225; });
            }
        });
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Deque<Eye> d = eyes.computeIfAbsent(p.getUniqueId(), k -> new ArrayDeque<>());
        if (d.size() >= 2) d.pollFirst();
        Eye e = new Eye(p.getLocation().clone(), System.currentTimeMillis() + LIFE);
        for (LivingEntity t : enemies(p, e.at, 15)) e.inside.add(t.getUniqueId());
        d.addLast(e);
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_PLACE, 1f, 1.2f);
        Msg.bar(p, "§e감시 눈을 뒀어요 (" + d.size() + "/2)");
        return true;
    }

    @Override
    public void reset(Player p) { eyes.remove(p.getUniqueId()); }
}
