package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.*;

/** 창귀 (B, 1.6.0): 내가 처치한 플레이어가 창귀가 됨: 가장 가까운 적을 30초 동안 따라다님 (공격 안 함), 창귀가 붙은 적은 나에게만 발광으로 보임 */
public class Changgwi extends Ability {
    static final String TAG = "ya_changgwi";
    private final Map<UUID, List<UUID>> ghosts = new HashMap<>();
    private static boolean listening;

    public Changgwi() {
        super("changgwi", "창귀", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "내가 처치한 플레이어가 창귀가 됨\n- 창귀: 가장 가까운 적을 30초 동안 따라다님 (공격은 안 함)\n- 창귀가 붙은 적은 나에게 발광으로 보임", SAME);
        Fx.onClear(ghosts::clear);
    }

    @Override
    public void onGain(Player p) {
        if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Tame(), plugin()); }
        tick(10, q -> {
            List<UUID> l = ghosts.get(q.getUniqueId());
            if (l == null) return;
            l.removeIf(u -> !(Bukkit.getEntity(u) instanceof Mob m) || !m.isValid());
            for (UUID u : l) if (Bukkit.getEntity(u) instanceof Mob m && m.getTarget() != null) Fx.glowFor(q, m.getTarget(), 0.7);
        });
    }

    @Override
    public void onKill(Player p, Player victim) {
        Zombie z = Minions.likeness(this, p, victim.getLocation(), victim, "§8창귀 " + victim.getName(), 20, 0, 30);
        z.addScoreboardTag(TAG);
        z.setInvulnerable(true);
        ghosts.computeIfAbsent(p.getUniqueId(), k -> new ArrayList<>()).add(z.getUniqueId());
    }

    @Override
    public void reset(Player p) {
        List<UUID> l = ghosts.remove(p.getUniqueId());
        if (l != null) for (UUID u : l) { Entity e = Bukkit.getEntity(u); if (e != null) e.remove(); }
    }

    static final class Tame implements Listener {
        @EventHandler(priority = EventPriority.LOWEST)
        public void onHit(EntityDamageByEntityEvent e) { if (e.getDamager().getScoreboardTags().contains(TAG)) e.setCancelled(true); }
    }
}
