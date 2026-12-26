package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 웅녀 (B, 1.6.0): 경기 시작 후 5분을 버티면 사람이 됨: 최대 체력 +6, 힘 I. 그 전에는 아무 효과 없음 */
public class Ungnyeo extends Ability {
    static final int NEED = 300;
    private final Map<UUID, Integer> sec = new HashMap<>();

    public Ungnyeo() {
        super("ungnyeo", "웅녀", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "경기 시작 후 5분을 버티면 사람이 됨\n- 사람이 되기 전: 아무 효과 없음\n- 사람이 된 뒤: 최대 체력 +6, 힘 I", SAME);
        Fx.onClear(sec::clear);
    }

    boolean human(Player p) { return sec.getOrDefault(p.getUniqueId(), 0) >= NEED; }

    @Override
    public void onGain(Player p) {
        if (human(p)) Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, "ungnyeo_human", 6, AttributeModifier.Operation.ADD_NUMBER);
        tick(20, q -> {
            if (!plugin().game().running() || q.isDead()) return;
            if (human(q)) { if (plugin().game().canUseAbility(q)) buff(q, PotionEffectType.STRENGTH, 1.6, 1); return; }
            int s = sec.merge(q.getUniqueId(), 1, Integer::sum);
            if (s == NEED) {
                Attrs.add(q, Attribute.GENERIC_MAX_HEALTH, "ungnyeo_human", 6, AttributeModifier.Operation.ADD_NUMBER);
                Msg.send(q, "§d5분을 버텨 사람이 되었어요! §7(최대 체력 +6, 힘 I)");
                q.playSound(q.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
            }
        });
    }

    @Override
    public void reset(Player p) { sec.remove(p.getUniqueId()); Attrs.remove(p, Attribute.GENERIC_MAX_HEALTH, "ungnyeo_human"); }
}
