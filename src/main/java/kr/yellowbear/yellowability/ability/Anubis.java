package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 아누비스 (GOD, 1.6.0): 철괴 우클릭 = 바라보는 적과 지금 체력을 맞바꿈 (15칸, 각자 최대 체력까지). 패시브: 체력 6 이하일 때 받는 피해 30% 감소 */
public class Anubis extends Ability {
    static final int RANGE = 15;

    public Anubis() {
        super("anubis", "아누비스", Grade.GOD, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 90, 0,
                "바라보는 적과 현재 체력을 맞바꿈 (최대 " + RANGE + "칸)\n- 각자의 최대 체력을 넘지는 못함",
                "체력 6 이하일 때 받는 피해 30% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, RANGE);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        double mine = p.getHealth(), theirs = t.getHealth();
        double tMax = t.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH).getValue();
        double pTo = Math.max(0.5, Math.min(maxHealth(p), theirs)), tTo = Math.max(0.5, Math.min(tMax, mine));
        if (pTo > mine && Fx.noHeal(p)) pTo = mine; // 1.6.5: 회복 불가 상태면 올라가지 않음
        if (tTo > theirs && Fx.noHeal(t)) tTo = theirs;
        p.setHealth(pTo);
        t.setHealth(tTo);
        for (LivingEntity e : new LivingEntity[]{p, t}) e.getWorld().spawnParticle(Particle.SOUL, e.getLocation().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.02);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 1.2f, 0.8f);
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (p.getHealth() <= 6) e.setDamage(e.getDamage() * 0.7); }
}
