package kr.yellowbear.yellowability.ability;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;

/** 까치발 (C, 1.6.0): 발소리가 나지 않음, 웅크리고 걸어도 느려지지 않음 */
public class Tiptoe extends Ability {
    static final String KEY = "tiptoe_sneak";

    public Tiptoe() {
        super("tiptoe", "까치발", Grade.F, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "발소리 등 내 몸에서 나는 소리가 모두 나지 않음\n- 웅크리고 걸어도 느려지지 않음", SAME);
    }

    @Override
    public void onGain(Player p) {
        p.setSilent(true);
        Attrs.add(p, Attribute.PLAYER_SNEAKING_SPEED, KEY, 0.7, AttributeModifier.Operation.ADD_NUMBER);
        tick(20, q -> { if (!q.isSilent()) q.setSilent(true); });
    }

    @Override
    public void reset(Player p) { p.setSilent(false); Attrs.remove(p, Attribute.PLAYER_SNEAKING_SPEED, KEY); }
}
