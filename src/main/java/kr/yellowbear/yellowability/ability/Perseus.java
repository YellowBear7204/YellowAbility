package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Material;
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

/** 페르세우스 (SS, 1.6.0): 철괴 우클릭 = 앞쪽 10칸·60도의 적을 2.5초 동안 돌로 (이동·공격 불가, 대신 받는 피해 50% 감소) */
public class Perseus extends Ability {
    static final double RANGE = 10, DEG = 60, SEC = 2.5;
    static final Map<UUID, Long> STONE = new HashMap<>();
    private static boolean listening;

    public Perseus() {
        super("perseus", "페르세우스", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 50, 2,
                "메두사의 머리를 들어 앞쪽의 적을 돌로 만듦 (10칸, 60도, 2.5초 동안)\n- 대상: 이동·공격 불가, 대신 받는 피해 50% 감소",
                null);
    }

    @Override
    public String durationText() { return "2.5초"; }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Stone(), plugin()); Fx.onClear(STONE::clear); } }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        var ts = cone(p, RANGE, DEG);
        if (ts.isEmpty()) return fail(p, "앞쪽에 적이 없어요");
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1f, 1.8f);
        for (LivingEntity t : ts) {
            double s = Fx.hold(t, SEC, false);
            if (s <= 0) continue;
            STONE.put(t.getUniqueId(), System.currentTimeMillis() + (long) (s * 1000));
            t.getWorld().spawnParticle(Particle.BLOCK, t.getLocation().add(0, 1, 0), 25, 0.3, 0.6, 0.3, Material.STONE.createBlockData());
        }
        return true;
    }

    static final class Stone implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onHurt(EntityDamageEvent e) {
            if (STONE.isEmpty() || STONE.getOrDefault(e.getEntity().getUniqueId(), 0L) < System.currentTimeMillis()) return;
            e.setDamage(e.getDamage() * 0.5);
        }
    }
}
