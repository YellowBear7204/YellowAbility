package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 네메시스 (L, 1.6.0): 철괴 우클릭 = 최근 10초 동안 내가 받은 피해를 바라보는 적(15칸)에게 그대로 돌려줌 (최대 20, 방어구 무시) */
public class Nemesis extends Ability {
    static final int RANGE = 15;

    public Nemesis() {
        super("nemesis", "네메시스", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 55, 0,
                "최근 10초 동안 내가 받은 피해를 바라보는 적에게 그대로 돌려줌 (최대 " + RANGE + "칸)\n- 최대 피해 20, 방어구 무시",
                null);
    }

    @Override
    public void onGain(Player p) { Fx.watchHurt(p); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        double d = Math.min(20, Fx.damageTaken(p, 10_000));
        if (d <= 0) return fail(p, "최근 10초 동안 받은 피해가 없어요");
        LivingEntity t = aim(p, target, RANGE);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        t.getWorld().spawnParticle(Particle.CRIT, t.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.2);
        p.getWorld().playSound(t.getLocation(), Sound.ENTITY_EVOKER_FANGS_ATTACK, 1.5f, 0.6f);
        hurtPierce(p, t, Math.round(d * 10) / 10.0);
        return true;
    }
}
