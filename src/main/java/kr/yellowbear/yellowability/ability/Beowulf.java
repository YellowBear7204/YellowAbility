package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 베오울프 (S, 1.6.0): 맨손으로 때리면 피해 8. 맨손일 때 공격 대기시간 없음, 받는 피해 10% 감소 */
public class Beowulf extends Ability {
    public Beowulf() {
        super("beowulf", "베오울프", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "맨손으로 때리면 피해 8\n- 맨손일 때 공격 대기시간 없음\n- 공격 딜레이 없음 설정이면: 맨손으로 맞은 적의 무적 시간이 절반\n- 맨손일 때 받는 피해 10% 감소", SAME);
    }

    static boolean bare(Player p) { return p.getInventory().getItemInMainHand().getType() == Material.AIR; }

    @Override
    public void onGain(Player p) { tick(5, q -> { if (bare(q)) Fx.attackSpeed(q, "beowulf_fist", 1, 0.4); }); }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!bare(p)) return;
        e.setDamage(8);
        if (Fx.noDelay() && e.getEntity() instanceof LivingEntity t) Fx.quickHit(t, 0.5);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (bare(p)) e.setDamage(e.getDamage() * 0.9); }

    @Override
    public void reset(Player p) { Fx.unattr(p, "beowulf_fist"); }
}
