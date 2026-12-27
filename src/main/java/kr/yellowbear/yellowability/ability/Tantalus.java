package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 탄탈로스 (B, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)이 15초 동안 먹고 마실 수 없음 (음식·물약·황금 사과) + 허기 III. 그동안 배고픔 고정에서 빠짐 */
public class Tantalus extends Ability {
    static final int SEC = 15;
    static final Map<UUID, Long> THIRST = new HashMap<>();
    private static boolean listening;

    public Tantalus() {
        super("tantalus", "탄탈로스", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, SEC,
                "바라보는 적 플레이어가 먹고 마실 수 없게 함 (최대 15칸, 15초 동안)\n- 음식·마시는 물약·황금 사과 모두 불가 (던지는 물약은 막지 못함)\n- 대상: 허기 III",
                null);
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Lips(), plugin()); Fx.onClear(THIRST::clear); } }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 15);
        if (!(t instanceof Player q)) return fail(p, "바라보는 적 플레이어가 없어요");
        THIRST.put(q.getUniqueId(), System.currentTimeMillis() + SEC * 1000L);
        if (Fx.factor(q, "potion:hunger") > 0) Fx.starve(q, SEC);
        effect(q, PotionEffectType.HUNGER, SEC, 3);
        q.playSound(q.getLocation(), Sound.ENTITY_PLAYER_BURP, 1f, 0.5f);
        Msg.bar(q, "§c" + SEC + "초 동안 먹고 마실 수 없어요");
        return true;
    }

    static final class Lips implements Listener {
        @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
        public void onEat(PlayerItemConsumeEvent e) {
            Long u = THIRST.get(e.getPlayer().getUniqueId());
            if (u == null) return;
            if (u < System.currentTimeMillis()) { THIRST.remove(e.getPlayer().getUniqueId()); return; }
            e.setCancelled(true);
            Msg.bar(e.getPlayer(), "§c지금은 먹고 마실 수 없어요");
        }
    }
}
