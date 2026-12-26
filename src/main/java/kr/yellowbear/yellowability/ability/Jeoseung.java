package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 저승사자 (L, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)의 이름을 부름. 20초 안에 같은 적을 3번 부르면 피해 14 (방어구 무시). 부를 때마다 그 적 화면에 자기 이름 */
public class Jeoseung extends Ability {
    static final int RANGE = 15;
    record Call(UUID who, int times, long first) {}
    private final Map<UUID, Call> calls = new HashMap<>();

    public Jeoseung() {
        super("jeoseung", "저승사자", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 4, 0,
                "바라보는 적의 이름을 부름 (최대 " + RANGE + "칸)\n- 20초 안에 같은 적을 3번 부르면 피해 14 (방어구 무시)\n- 부를 때마다 그 적의 화면에 자기 이름이 뜸\n- 3번째로 부른 뒤에는 쿨타임 30초",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, RANGE);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        long now = System.currentTimeMillis();
        Call c = calls.get(p.getUniqueId());
        if (c == null || !c.who().equals(t.getUniqueId()) || now - c.first() > 20_000) c = new Call(t.getUniqueId(), 0, now);
        int n = c.times() + 1;
        if (t instanceof Player q) { q.sendTitle("§4" + q.getName(), "§7누군가 이름을 불렀습니다 (" + n + "/3)", 0, 30, 10); q.playSound(q.getLocation(), Sound.BLOCK_BELL_RESONATE, 1f, 0.5f); }
        t.getWorld().spawnParticle(Particle.SOUL, t.getLocation().add(0, 2, 0), 6, 0.2, 0.2, 0.2, 0.01);
        if (n >= 3) {
            calls.remove(p.getUniqueId());
            p.getWorld().playSound(t.getLocation(), Sound.ENTITY_WITHER_SKELETON_DEATH, 1.2f, 0.5f);
            hurtPierce(p, t, 14);
            org.bukkit.Bukkit.getScheduler().runTask(plugin(), () -> plugin().abilities().setReady(p, System.currentTimeMillis() + 30_000L)); // 1.6.1: 3번째 뒤에는 쿨타임 30초
        } else {
            calls.put(p.getUniqueId(), new Call(t.getUniqueId(), n, c.first()));
            Msg.bar(p, "§7" + t.getName() + " (" + n + "/3)");
        }
        return true;
    }

    @Override
    public void reset(Player p) { calls.remove(p.getUniqueId()); }
}
