package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;

/** 트롤 (S, 1.6.0): 3초마다 체력 1 회복, 불에 타는 동안에는 회복되지 않음 */
public class Troll extends Ability {
    public Troll() {
        super("troll", "트롤", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "3초마다 체력 1 회복\n- 불에 타는 동안에는 회복되지 않음", SAME);
    }

    @Override
    public void onGain(Player p) { tick(60, q -> { if (q.getFireTicks() <= 0 && plugin().game().canUseAbility(q)) heal(q, 1); }); }
}
