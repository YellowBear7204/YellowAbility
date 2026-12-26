package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 시간 도둑 (SS, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)의 능력 쿨타임을 처음부터 다시. 패시브: 근접 타격마다 대상 쿨타임 +3초, 내 쿨타임 -1초 */
public class TimeThief extends Ability {
    static final int RANGE = 15;

    public TimeThief() {
        super("timethief", "시간 도둑", Grade.SS, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 50, 0,
                "바라보는 적 플레이어의 능력 쿨타임을 처음부터 다시 돌게 함 (최대 " + RANGE + "칸)\n- 쿨타임이 없던 적은 그 능력의 쿨타임만큼 기다려야 함",
                "플레이어를 근접 타격할 때마다 대상 쿨타임 +3초 (최대 +15초), 내 쿨타임 -1초");
        Fx.onClear(ADDED::clear);
    }

    /** 1.6.1: 때려서 늘린 쿨타임 (적마다 합쳐서 최대 15초, 그 적이 능력을 다시 쓸 수 있게 되면 처음부터) */
    private static final java.util.Map<java.util.UUID, Integer> ADDED = new java.util.HashMap<>();
    static final int MAX_ADD = 15;

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, RANGE);
        if (!(t instanceof Player q)) return fail(p, "바라보는 적 플레이어가 없어요");
        plugin().abilities().restartCooldown(q);
        q.getWorld().spawnParticle(Particle.REVERSE_PORTAL, q.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.05);
        q.playSound(q.getLocation(), Sound.BLOCK_BELL_RESONATE, 1f, 1.6f);
        Msg.bar(q, "§5시간을 도둑맞았어요! 능력 쿨타임이 처음부터 다시 돌아요");
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player q)) return;
        if (plugin().abilities().cooldownLeft(q) == 0) ADDED.remove(q.getUniqueId());
        int had = ADDED.getOrDefault(q.getUniqueId(), 0), add = Math.min(3, MAX_ADD - had);
        if (add > 0) { plugin().abilities().addCooldown(q, add); ADDED.put(q.getUniqueId(), had + add); }
        plugin().abilities().addCooldown(p, -1);
    }
}
