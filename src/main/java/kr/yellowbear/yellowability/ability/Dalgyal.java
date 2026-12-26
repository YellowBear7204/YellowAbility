package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.Set;

/** 달걀귀신 (C, 1.6.0): 내 이름표가 다른 플레이어에게 보이지 않음, 발광 효과에 걸리지 않음 */
public class Dalgyal extends Ability {
    private static boolean resisting;

    public Dalgyal() {
        super("dalgyal", "달걀귀신", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "내 이름표가 다른 플레이어에게 보이지 않음\n- 발광 효과에 걸리지 않음", SAME);
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.GLOWING); }

    @Override
    public void onGain(Player p) {
        Fx.hideName(p, 0);
        p.removePotionEffect(PotionEffectType.GLOWING);
        p.setGlowing(false);
        if (!resisting) { resisting = true; Fx.resist((t, kind) -> kind.equals("potion:glowing") && t instanceof Player q && plugin().abilities().has(q, this) ? 0 : 1); }
        tick(10, q -> { if (q.isGlowing()) q.setGlowing(false); if (q.hasPotionEffect(PotionEffectType.GLOWING)) q.removePotionEffect(PotionEffectType.GLOWING); });
    }

    @Override
    public void reset(Player p) { Fx.showName(p); }
}
