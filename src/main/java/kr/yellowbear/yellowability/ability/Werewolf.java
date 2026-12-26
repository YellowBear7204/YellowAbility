package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 늑대인간 (A, 1.6.0): 밤: 힘 I + 신속 I + 4초마다 체력 1 회복. 낮: 아무 효과 없음 */
public class Werewolf extends Ability {
    private final Map<UUID, Integer> beat = new HashMap<>();

    public Werewolf() {
        super("werewolf", "늑대인간", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "밤이 되면 늑대로 변함\n- 밤: 힘 I + 신속 I + 4초마다 체력 1 회복\n- 낮: 아무 효과 없음", SAME);
    }

    @Override
    public void onGain(Player p) {
        tick(20, q -> {
            if (!night(q.getWorld().getTime()) || !plugin().game().canUseAbility(q)) return;
            buff(q, PotionEffectType.STRENGTH, 1.6, 1);
            buff(q, PotionEffectType.SPEED, 1.6, 1);
            int n = beat.merge(q.getUniqueId(), 1, Integer::sum);
            if (n % 4 == 0) heal(q, 1);
        });
    }

    @Override
    public void reset(Player p) { beat.remove(p.getUniqueId()); }
}
