package kr.yellowbear.yellowability.ability;

import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Ravager;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 이슈타르 (S, 1.6.0): 철괴 우클릭 = 하늘의 황소 (15초): 가까운 적에게 돌진해 피해 6 + 멀리 밀침, 체력 30 */
public class Ishtar extends Ability {
    static final int SEC = 15;

    public Ishtar() {
        super("ishtar", "이슈타르", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 45, SEC,
                "하늘의 황소를 부름 (15초 동안)\n- 황소: 가까운 적에게 돌진해 피해 6 (보통 난이도 기준, 난이도에 따라 달라짐) + 멀리 밀침\n- 체력 30, 죽으면 사라짐",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Ravager r = p.getWorld().spawn(p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(-1.5)), Ravager.class, m -> {
            m.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(30);
            m.setHealth(30);
            m.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE).setBaseValue(6);
            m.getAttribute(Attribute.GENERIC_ATTACK_KNOCKBACK).setBaseValue(2.5);
            m.setCustomName("§6하늘의 황소");
            m.setCustomNameVisible(true);
            m.setPatrolLeader(false);
            m.setCanJoinRaid(false);
        });
        Minions.own(this, p, track(p, r), SEC); // 1.6.5: 경기가 끝나거나 능력이 바뀌면 황소도 바로 사라짐 (예전엔 15초까지 남았음)
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1.5f, 1f);
        return true;
    }
}
