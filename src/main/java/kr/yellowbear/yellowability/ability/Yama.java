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
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.potion.PotionEffectType;

/**
 * 염라대왕 (GOD, 1.6.0): 철괴 우클릭 = 바라보는 적을 심판 (20칸). 피해 = 6 + 그 적이 이번 경기에서 처치한 수 × 4 (최대 20), 방어구 무시.
 * 패시브: 내가 죽으면 처치자에게 시듦 II 10초
 */
public class Yama extends Ability {
    static final int RANGE = 20;
    private static boolean listening;

    public Yama() {
        super("yama", "염라대왕", Grade.GOD, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 80, 0,
                "바라보는 적을 심판함 (최대 " + RANGE + "칸)\n- 피해 = 6 + 그 적이 이번 경기에서 처치한 수 × 4 (최대 20)\n- 방어구를 무시함",
                "내가 죽으면 처치자에게 시듦 II 10초");
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Curse(), plugin()); } }

    static double judged(int kills) { return Math.min(20, 6 + kills * 4); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, RANGE);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        int k = t instanceof Player q ? plugin().game().killsOf(q.getUniqueId()) : 0;
        t.getWorld().strikeLightningEffect(t.getLocation());
        t.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, t.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.03);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 1.5f, 0.5f);
        hurtPierce(p, t, judged(k));
        return true;
    }

    final class Curse implements Listener {
        @EventHandler(priority = EventPriority.LOWEST)
        public void onDeath(PlayerDeathEvent e) {
            Player v = e.getEntity(), k = kr.yellowbear.yellowability.GameListener.killer(v);
            if (k == null || k == v || !plugin().abilities().has(v, Yama.this)) return;
            Bukkit.getScheduler().runTask(plugin(), () -> { if (k.isOnline() && !k.isDead()) effect(k, PotionEffectType.WITHER, 10, 2); });
        }
    }
}
