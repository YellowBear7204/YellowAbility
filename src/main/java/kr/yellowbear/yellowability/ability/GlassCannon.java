package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.GameListener;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 유리 대포 (SS, 1.6.0): 주는 피해 50% 증가 (근접·화살·기술), 받는 피해도 50% 증가 */
public class GlassCannon extends Ability {
    private static boolean listening;

    public GlassCannon() {
        super("glasscannon", "유리 대포", Grade.SS, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "주는 피해 50% 증가\n- 받는 피해도 50% 증가", SAME);
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Glass(), plugin()); } }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        e.setDamage(e.getDamage() * 1.5);
    }

    final class Glass implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onHit(EntityDamageByEntityEvent e) {
            if (Installment.paying()) return; // 1.6.3: 할부로 나중에 들어온 피해에 1.5배를 또 곱하지 않음
            Player by = GameListener.attacker(e.getDamager());
            if (by == null && e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player s) by = s;
            if (by == null || by == e.getEntity() || !plugin().abilities().has(by, GlassCannon.this) || !plugin().game().canUseAbility(by)) return;
            e.setDamage(e.getDamage() * 1.5);
        }
    }
}
