package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.Set;

/** 불면증 (C, 1.6.0): 실명·멀미·어둠에 걸리지 않음, 잠드는 능력 효과도 받지 않음 */
public class Insomnia extends Ability {
    static final Set<PotionEffectType> NO = Set.of(PotionEffectType.BLINDNESS, PotionEffectType.NAUSEA, PotionEffectType.DARKNESS);
    private static boolean resisting;

    public Insomnia() {
        super("insomnia", "불면증", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "실명·멀미·어둠에 걸리지 않음\n- 잠드는 능력 효과도 받지 않음", SAME);
    }

    @Override
    public Set<PotionEffectType> immune() { return NO; }

    @Override
    public void onGain(Player p) {
        for (PotionEffectType t : NO) p.removePotionEffect(t);
        if (resisting) return;
        resisting = true;
        Fx.resist((t, kind) -> t instanceof Player q && plugin().abilities().has(q, this) && plugin().game().canUseAbility(q)
                && (kind.equals("sleep") || kind.equals("potion:blindness") || kind.equals("potion:nausea") || kind.equals("potion:darkness")) ? 0 : 1);
    }
}
