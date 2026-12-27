package kr.yellowbear.yellowability.ability;

import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

/** 전투 자극제 (A, 1.6.0): 철괴 우클릭 = 체력 4를 내고 8초 동안 신속 II + 공격 대기시간 30% 감소 (체력 4 이하면 못 씀) */
public class Stimpack extends Ability {
    static final int SEC = 8;

    public Stimpack() {
        super("stimpack", "전투 자극제", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 20, SEC,
                "체력 4를 내고 8초 동안 몸을 끌어올림\n- 신속 II + 공격 대기시간 30% 감소\n- 공격 딜레이가 없는 설정(기본)에서는 대신 맞은 적의 무적 시간 30% 감소\n- 체력 4 이하면 쓸 수 없음",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (p.getHealth() <= 4) return fail(p, "체력이 4보다 많아야 써요");
        p.setHealth(p.getHealth() - 4);
        activate(p, SEC);
        buff(p, PotionEffectType.SPEED, SEC, 2);
        Fx.attackSpeed(p, "stimpack_rush", 1 / 0.7 - 1, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_HONEY_BOTTLE_DRINK, 1.5f, 1.6f);
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (active(p) && Fx.noDelay() && e.getEntity() instanceof LivingEntity t) Fx.quickHit(t, 0.3); }

    @Override
    public void reset(Player p) { deactivate(p); Fx.unattr(p, "stimpack_rush"); }
}
