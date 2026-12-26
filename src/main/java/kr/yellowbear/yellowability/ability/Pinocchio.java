package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 피노키오 (B, 1.6.0): 플레이어를 10번 때릴 때마다 근접 공격 거리 +0.5칸 (최대 +2칸), 죽으면 처음부터 */
public class Pinocchio extends Ability {
    static final String KEY = "pinocchio_nose";
    private final Map<UUID, Integer> hits = new HashMap<>();
    private boolean listening;

    public Pinocchio() {
        super("pinocchio", "피노키오", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "플레이어를 때릴 때마다 코가 길어짐\n- 10번 때릴 때마다 근접 공격 거리 +0.5칸 (최대 +2칸)\n- 죽으면 처음부터", SAME);
        Fx.onClear(hits::clear);
    }

    void apply(Player p) {
        Attrs.remove(p, Attribute.PLAYER_ENTITY_INTERACTION_RANGE, KEY);
        double r = Math.min(2, 0.5 * (hits.getOrDefault(p.getUniqueId(), 0) / 10));
        if (r > 0) Attrs.add(p, Attribute.PLAYER_ENTITY_INTERACTION_RANGE, KEY, r, AttributeModifier.Operation.ADD_NUMBER);
    }

    @Override
    public void onGain(Player p) {
        apply(p);
        if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler public void onDeath(PlayerDeathEvent e) { if (hits.remove(e.getEntity().getUniqueId()) != null) Attrs.remove(e.getEntity(), Attribute.PLAYER_ENTITY_INTERACTION_RANGE, KEY); }
        }, plugin()); }
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        int n = hits.merge(p.getUniqueId(), 1, Integer::sum);
        if (n % 10 == 0 && n <= 40) { apply(p); Msg.bar(p, "§6코가 길어졌어요! 공격 거리 +" + (0.5 * (n / 10))); }
    }

    @Override
    public void reset(Player p) { hits.remove(p.getUniqueId()); Attrs.remove(p, Attribute.PLAYER_ENTITY_INTERACTION_RANGE, KEY); }
}
