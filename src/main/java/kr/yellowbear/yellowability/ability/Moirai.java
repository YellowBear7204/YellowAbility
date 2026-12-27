package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 모이라이 (B, 1.6.0): 철괴 우클릭 = 바라보는 적(12칸)의 운명의 실 (6초), 그 적이 다음에 받는 근접 피해 1번이 1.5배 */
public class Moirai extends Ability {
    static final Map<UUID, Long> FATE = new HashMap<>();
    private static boolean listening;

    public Moirai() {
        super("moirai", "모이라이", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 30, 6,
                "바라보는 적의 운명의 실을 당김 (최대 12칸, 6초 동안)\n- 그 적이 다음에 받는 근접 피해 1번이 1.5배",
                null);
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Cut(), plugin()); Fx.onClear(FATE::clear); } }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 12);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        FATE.put(t.getUniqueId(), System.currentTimeMillis() + 6000);
        t.getWorld().spawnParticle(Particle.ENCHANT, t.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.3);
        t.getWorld().playSound(t.getLocation(), Sound.BLOCK_TRIPWIRE_CLICK_ON, 1.5f, 0.6f);
        return true;
    }

    static final class Cut implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onHit(EntityDamageByEntityEvent e) {
            if (FATE.isEmpty() || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK || Ability.dealing() || Installment.paying()) return; // 1.6.5: 능력 피해(같은 원인 이름)는 근접이 아님
            Long u = FATE.remove(e.getEntity().getUniqueId());
            if (u == null || u < System.currentTimeMillis()) return;
            e.setDamage(e.getDamage() * 1.5);
            e.getEntity().getWorld().playSound(e.getEntity().getLocation(), Sound.BLOCK_TRIPWIRE_DETACH, 1.5f, 0.6f);
        }
    }
}
