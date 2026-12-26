package kr.yellowbear.yellowability.ability;

import org.bukkit.potion.PotionEffectType;

import java.util.Set;

/** 면역 (SS, 1.6.0): 나쁜 상태 효과에 전혀 걸리지 않음 (구속·실명·독·시듦·나약함·멀미·공중 부양 등). 이동 불가·능력 봉인 같은 능력 고유 효과는 못 막음 */
public class Immunity extends Ability {
    public Immunity() {
        super("immunity", "면역", Grade.SS, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "나쁜 상태 효과에 전혀 걸리지 않음\n- 구속·실명·독·시듦·나약함·멀미·공중 부양 등\n- 이동 불가·능력 봉인 같은 능력 고유 효과는 막지 못함", SAME);
    }

    @Override
    public Set<PotionEffectType> immune() { return Fx.BAD; }
}
