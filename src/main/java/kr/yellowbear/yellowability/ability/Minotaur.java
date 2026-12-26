package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 미노타우로스 (S, 1.6.0): 좁은 곳(머리 위 3칸 안에 블록)에서 근접 피해 +3, 받는 피해 20% 감소 */
public class Minotaur extends Ability {
    public Minotaur() {
        super("minotaur", "미노타우로스", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "좁은 곳에서 강해짐 (머리 위 3칸 안에 블록이 있을 때)\n- 근접 피해 +3, 받는 피해 20% 감소", SAME);
    }

    static boolean cramped(Player p) {
        var b = p.getEyeLocation().getBlock();
        for (int y = 1; y <= 3; y++) if (b.getRelative(0, y, 0).getType().isSolid()) return true;
        return false;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (cramped(p)) e.setDamage(e.getDamage() + 3); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (cramped(p)) e.setDamage(e.getDamage() * 0.8); }
}
