package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 여포 (S, 1.6.0): 8칸 안에 적이 2명 이상이면 근접 피해 +3, 받는 피해 30% 감소 */
public class Lubu extends Ability {
    public Lubu() {
        super("lubu", "여포", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "8칸 안에 적이 2명 이상이면 강해짐 (몹·동물도 셈)\n- 근접 피해 +3, 받는 피해 30% 감소", SAME);
    }

    boolean crowded(Player p) { return enemies(p, 8).size() >= 2; }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (crowded(p)) e.setDamage(e.getDamage() + 3); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (crowded(p)) e.setDamage(e.getDamage() * 0.7); }
}
