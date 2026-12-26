package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** 놀부 (B, 1.6.0): 12칸 안에 있는 적은 자연 회복이 되지 않음 (/ya regen 포함). 물약·황금 사과·능력으로는 회복됨 */
public class Nolbu extends Ability {
    private static boolean ruled;

    public Nolbu() {
        super("nolbu", "놀부", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "12칸 안에 있는 적은 자연 회복이 되지 않음\n- 물약·황금 사과·능력으로는 회복됨", SAME);
    }

    @Override
    public void onGain(Player p) {
        if (ruled) return;
        ruled = true;
        Fx.noRegen(q -> {
            for (Player o : q.getWorld().getPlayers()) {
                if (o == q || o.isDead() || !plugin().abilities().has(o, this) || !plugin().game().canUseAbility(o)) continue;
                if (o.getLocation().distanceSquared(q.getLocation()) <= 144 && hostile(o, q)) return true;
            }
            return false;
        });
    }
}
