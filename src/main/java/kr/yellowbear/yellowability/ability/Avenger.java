package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.GameListener;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 복수자 (A, 1.6.0): 나를 마지막으로 때린 플레이어에게 주는 피해 +3, 그 플레이어는 10초 동안 나에게만 발광으로 보임 */
public class Avenger extends Ability {
    private final Map<UUID, UUID> foe = new HashMap<>();

    public Avenger() {
        super("avenger", "복수자", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "나를 마지막으로 때린 플레이어에게 주는 피해 +3\n- 그 플레이어는 10초 동안 발광으로 보임 (나에게만)\n- 다른 플레이어에게 맞으면 대상이 바뀜", SAME);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!(e instanceof EntityDamageByEntityEvent b)) return;
        Player by = GameListener.attacker(b.getDamager());
        if (by == null && b.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player s) by = s;
        if (by == null || by == p) return;
        foe.put(p.getUniqueId(), by.getUniqueId());
        Fx.glowFor(p, by, 10);
    }

    double extra(Player p, Entity t) { UUID f = foe.get(p.getUniqueId()); return f != null && f.equals(t.getUniqueId()) ? 3 : 0; }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { e.setDamage(e.getDamage() + extra(p, e.getEntity())); }

    @Override
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) { e.setDamage(e.getDamage() + extra(p, e.getEntity())); }

    @Override
    public void reset(Player p) { foe.remove(p.getUniqueId()); }
}
