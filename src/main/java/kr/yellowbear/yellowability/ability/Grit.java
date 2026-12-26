package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;

/** 끈기 (C, 1.6.0): 구속 효과가 걸리는 시간 절반, 이동 불가 효과도 절반 */
public class Grit extends Ability {
    private static boolean resisting;

    public Grit() {
        super("grit", "끈기", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "구속 효과가 걸리는 시간이 절반으로 줄어듦\n- 이동 불가 효과도 절반", SAME);
    }

    @Override
    public void onGain(Player p) {
        if (resisting) return;
        resisting = true;
        Fx.resist((t, kind) -> t instanceof Player q && plugin().abilities().has(q, this) && plugin().game().canUseAbility(q)
                && (kind.equals("potion:slowness") || kind.equals("root") || kind.equals("hold")) ? 0.5 : 1);
    }
}
