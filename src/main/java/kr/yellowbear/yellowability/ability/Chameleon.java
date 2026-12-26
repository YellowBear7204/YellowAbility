package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 카멜레온 (A, 1.6.0): 2초 동안 가만히 서 있으면 모습이 사라짐 (다른 플레이어에게 안 보임). 움직이거나 때리면 드러나고 3초 동안 신속 II */
public class Chameleon extends Ability {
    private final Map<UUID, Location> spot = new HashMap<>();
    private final Map<UUID, Integer> still = new HashMap<>();
    private final Set<UUID> hidden = new HashSet<>();

    public Chameleon() {
        super("chameleon", "카멜레온", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "2초 동안 가만히 서 있으면 모습이 사라짐\n- 움직이거나 때리면 바로 드러남\n- 드러난 직후 3초 동안 신속 II", SAME);
        Fx.onClear(() -> { for (UUID u : new HashSet<>(hidden)) { Player q = Bukkit.getPlayer(u); if (q != null) show(q, false); } });
    }

    void hide(Player p) {
        if (!hidden.add(p.getUniqueId())) return;
        for (Player v : Bukkit.getOnlinePlayers()) if (v != p && v.getGameMode() != org.bukkit.GameMode.SPECTATOR) v.hidePlayer(plugin(), p);
        p.getWorld().spawnParticle(Particle.WAX_ON, p.getLocation().add(0, 1, 0), 10, 0.3, 0.6, 0.3, 0);
    }

    void show(Player p, boolean dash) {
        if (!hidden.remove(p.getUniqueId())) return;
        for (Player v : Bukkit.getOnlinePlayers()) if (v != p) v.showPlayer(plugin(), p);
        if (dash) buff(p, PotionEffectType.SPEED, 3, 2);
    }

    @Override
    public void onGain(Player p) {
        tick(2, q -> {
            Location now = q.getLocation(), was = spot.put(q.getUniqueId(), now.clone());
            boolean moved = was == null || was.getWorld() != now.getWorld() || was.distanceSquared(now) > 0.0025;
            if (moved || !plugin().game().canUseAbility(q)) { still.remove(q.getUniqueId()); show(q, moved); return; }
            if (still.merge(q.getUniqueId(), 1, Integer::sum) >= 20) hide(q);
        });
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { still.remove(p.getUniqueId()); show(p, true); }

    @Override
    public void reset(Player p) { show(p, false); spot.remove(p.getUniqueId()); still.remove(p.getUniqueId()); }
}
