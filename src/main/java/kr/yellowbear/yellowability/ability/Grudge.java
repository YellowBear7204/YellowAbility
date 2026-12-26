package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 울분 (S, 1.6.0): 받은 피해가 20 쌓일 때마다 다음 근접 타격 피해 +6 (1번분만 모아 둠, 죽으면 처음부터) */
public class Grudge extends Ability {
    private final Map<UUID, Double> taken = new HashMap<>();
    private final Set<UUID> ready = new HashSet<>();
    private boolean listening;

    public Grudge() {
        super("grudge", "울분", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "받은 피해가 20 쌓일 때마다 다음 근접 타격 피해 +6\n- 1번분만 모아 둘 수 있음, 죽으면 처음부터", SAME);
        Fx.onClear(() -> { taken.clear(); ready.clear(); });
    }

    @Override
    public void onGain(Player p) {
        if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler public void onDeath(PlayerDeathEvent e) { taken.remove(e.getEntity().getUniqueId()); ready.remove(e.getEntity().getUniqueId()); }
        }, plugin()); }
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        UUID u = p.getUniqueId();
        if (ready.contains(u)) return;
        double t = taken.getOrDefault(u, 0.0) + e.getDamage();
        if (t >= 20) { ready.add(u); t = 0; Msg.bar(p, "§c울분이 쌓였어요! 다음 근접 타격 피해 +6"); p.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, p.getLocation().add(0, 2, 0), 4, 0.3, 0.2, 0.3, 0); }
        taken.put(u, t);
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (ready.remove(p.getUniqueId())) e.setDamage(e.getDamage() + 6); }

    @Override
    public void reset(Player p) { taken.remove(p.getUniqueId()); ready.remove(p.getUniqueId()); }
}
