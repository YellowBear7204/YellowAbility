package kr.yellowbear.yellowability.ability;

import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 저금통 (C, 1.6.0): 적 플레이어를 20번 때릴 때마다 흡수 체력 +2 (최대 +4) */
public class PiggyBank extends Ability {
    static final String KEY = "piggybank_cap";
    private final Map<UUID, Integer> coins = new HashMap<>();

    public PiggyBank() {
        super("piggybank", "저금통", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "적 플레이어를 20번 때릴 때마다 흡수 체력 +2\n- 흡수 체력은 최대 +4까지 쌓임", SAME);
        Fx.onClear(coins::clear);
    }

    /** 흡수 체력 +add (이 능력으로 쌓인 것은 최대 cap) */
    static void absorb(Player p, String key, double add, double cap) {
        Attrs.add(p, Attribute.GENERIC_MAX_ABSORPTION, key, cap, AttributeModifier.Operation.ADD_NUMBER);
        var max = p.getAttribute(Attribute.GENERIC_MAX_ABSORPTION);
        double top = max == null ? cap : max.getValue();
        p.setAbsorptionAmount(Math.max(p.getAbsorptionAmount(), Math.min(top, Math.min(cap, p.getAbsorptionAmount()) + add)));
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        if (coins.merge(p.getUniqueId(), 1, Integer::sum) % 20 != 0) return;
        absorb(p, KEY, 2, 4);
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.6f);
    }

    @Override
    public void reset(Player p) { coins.remove(p.getUniqueId()); Attrs.remove(p, Attribute.GENERIC_MAX_ABSORPTION, KEY); }
}
