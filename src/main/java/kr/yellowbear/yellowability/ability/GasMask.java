package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.Set;

/** 방독면 (C, 1.6.0): 독에 걸리지 않음, 시듦이 걸리는 시간 절반 */
public class GasMask extends Ability {
    private static boolean resisting;

    public GasMask() {
        super("gasmask", "방독면", Grade.F, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "독에 걸리지 않음\n- 시듦이 걸리는 시간 절반", SAME);
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.POISON); }

    @Override
    public void onGain(Player p) {
        p.removePotionEffect(PotionEffectType.POISON);
        if (resisting) return;
        resisting = true;
        Fx.resist((t, kind) -> {
            if (!(t instanceof Player q) || !plugin().abilities().has(q, this) || !plugin().game().canUseAbility(q)) return 1;
            return kind.equals("potion:poison") ? 0 : kind.equals("potion:wither") ? 0.5 : 1;
        });
    }
}
