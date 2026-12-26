package kr.yellowbear.yellowability.ability;

import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.potion.PotionEffectType;

/**
 * 과부하 (L, 1.6.0): 철괴 우클릭 = 8초 동안 공격 대기시간 없음 + 신속 II, 활은 당기자마자 끝까지 당긴 것으로. 끝나면 구속 I 3초.
 * 공격 딜레이 없음 설정(기본)이면 이미 대기시간이 없으므로 맞은 적의 무적 시간(0.5초)을 절반으로 줄임
 */
public class Overclock extends Ability {
    static final int SEC = 8;

    public Overclock() {
        super("overclock", "과부하", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 60, SEC,
                "8초 동안 공격 대기시간이 없어짐\n- 신속 II\n- 활도 당기자마자 끝까지 당긴 것으로 침\n- 끝나면 구속 I 3초\n- 공격 딜레이 없음 설정이면: 맞은 적의 무적 시간이 절반",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        buff(p, PotionEffectType.SPEED, SEC, 2);
        Fx.attackSpeed(p, "overclock", 1, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 2f);
        repeat(p, SEC * 20, 2, i -> { if (i == 1 && p.isValid() && !p.isDead()) effect(p, PotionEffectType.SLOWNESS, 3, 1); return true; });
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (active(p) && Fx.noDelay() && e.getEntity() instanceof LivingEntity t) Fx.quickHit(t, 0.5); } // 1.6.3: 설명대로 공격 딜레이 없음 설정일 때만

    @Override
    public void onShoot(Player p, EntityShootBowEvent e) {
        if (!active(p) || !(e.getProjectile() instanceof AbstractArrow a)) return;
        a.setVelocity(a.getVelocity().normalize().multiply(3));
        a.setCritical(true);
    }

    @Override
    public void reset(Player p) { deactivate(p); Fx.unattr(p, "overclock"); }
}
