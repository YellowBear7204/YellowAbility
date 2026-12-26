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
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 도깨비 (S, 1.6.0): 철괴로 때린 적과 3초 동안 씨름 (둘 다 이동 불가, 서로 공격 불가), 끝나면 상대를 뒤로 내던짐 (피해 8). 패시브: 밤에 근접 피해 +1 */
public class Dokkaebi extends Ability {
    static final int SEC = 3;
    /** 씨름하는 둘 (양쪽으로) */
    static final Map<UUID, UUID> PAIR = new HashMap<>();
    private static boolean listening;

    public Dokkaebi() {
        super("dokkaebi", "도깨비", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.HIT, 35, SEC,
                "철괴로 때린 적과 씨름을 함 (3초 동안)\n- 둘 다 이동 불가, 서로 공격 불가\n- 끝나면 상대를 뒤로 내던짐 (피해 8)",
                "밤에 근접 피해 +1");
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Ring(), plugin()); Fx.onClear(PAIR::clear); } }

    @Override
    public boolean use(Player p, LivingEntity t, EntityDamageByEntityEvent hit) {
        if (t == null || !hostile(p, t)) return false;
        if (hit != null) hit.setCancelled(true);
        PAIR.put(p.getUniqueId(), t.getUniqueId()); PAIR.put(t.getUniqueId(), p.getUniqueId());
        Fx.root(p, SEC); Fx.root(t, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_RAVAGER_STUNNED, 1.2f, 1.2f);
        int died = p.getStatistic(org.bukkit.Statistic.DEATHS); // 1.6.3: 씨름 중에 죽었다 되살아나면 던지지 않음
        Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            if (!t.getUniqueId().equals(PAIR.get(p.getUniqueId()))) return;
            PAIR.remove(p.getUniqueId()); PAIR.remove(t.getUniqueId());
            Fx.unroot(p); Fx.unroot(t);
            if (!p.isOnline() || p.isDead() || !t.isValid() || t.isDead() || p.getStatistic(org.bukkit.Statistic.DEATHS) != died || !plugin().abilities().has(p, this)) return;
            Vector back = p.getLocation().getDirection().setY(0);
            if (back.lengthSquared() < 0.01) back = new Vector(0, 0, 1);
            shove(p, t, back.normalize().multiply(-1.4).setY(0.9));
            t.getWorld().spawnParticle(Particle.CLOUD, t.getLocation(), 15, 0.3, 0.3, 0.3, 0.05);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.5f, 0.6f);
            hurt(p, t, 8);
        }, SEC * 20L);
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (night(p.getWorld().getTime())) e.setDamage(e.getDamage() + 1); }

    static final class Ring implements Listener {
        @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
        public void onHit(EntityDamageByEntityEvent e) {
            if (PAIR.isEmpty() || dealing()) return;
            Player by = kr.yellowbear.yellowability.GameListener.attacker(e.getDamager());
            if (by != null && e.getEntity().getUniqueId().equals(PAIR.get(by.getUniqueId()))) e.setCancelled(true);
        }
    }
}
