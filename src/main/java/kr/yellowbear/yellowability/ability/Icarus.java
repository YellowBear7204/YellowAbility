package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

import java.util.*;

/** 이카로스 (SS, 1.6.0): 철괴 우클릭 = 8초 동안 자유 비행. 처음 높이보다 15칸 넘게 오르면 날개가 녹아 불붙음 3초 + 바로 추락. 끝나면 비행을 꼭 끔. 패시브: 낙하 피해 50% 감소 */
public class Icarus extends Ability {
    static final int SEC = 8;
    record Wing(double startY, boolean allowed) {}
    private final Map<UUID, Wing> wing = new HashMap<>();

    public Icarus() {
        super("icarus", "이카로스", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 50, SEC,
                "8초 동안 밀랍 날개로 자유롭게 날아다님\n- 처음 높이보다 15칸 넘게 오르면 날개가 녹음\n- 녹으면 나: 불붙음 3초 + 바로 추락\n- 나는 동안 활은 쏠 수 있음",
                "낙하 피해 50% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (wing.containsKey(p.getUniqueId())) return false;
        Wing w = new Wing(p.getLocation().getY(), p.getAllowFlight());
        wing.put(p.getUniqueId(), w);
        p.setAllowFlight(true);
        p.setVelocity(p.getVelocity().add(new Vector(0, 0.5, 0)));
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (wing.get(p.getUniqueId()) == w) p.setFlying(true); }, 3L);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1.5f, 1.2f);
        repeat(p, 2, SEC * 10 + 1, i -> {
            if (wing.get(p.getUniqueId()) != w) return false;
            if (i >= SEC * 10) { land(p, false); return false; }
            p.getWorld().spawnParticle(Particle.WHITE_ASH, p.getLocation().add(0, 1, 0), 6, 0.6, 0.3, 0.6, 0);
            if (p.getLocation().getY() > w.startY() + 15) { land(p, true); return false; }
            return true;
        });
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (wing.get(p.getUniqueId()) == w) land(p, false); }, SEC * 20L + 4);
        return true;
    }

    void land(Player p, boolean melt) {
        Wing w = wing.remove(p.getUniqueId());
        if (w == null) return;
        boolean keep = w.allowed() || p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR;
        if (!keep) { p.setFlying(false); p.setAllowFlight(false); }
        if (melt) {
            p.setFireTicks(Math.max(p.getFireTicks(), 60));
            p.setVelocity(new Vector(0, -0.8, 0));
            p.getWorld().playSound(p.getLocation(), Sound.BLOCK_FIRE_EXTINGUISH, 1.5f, 0.8f);
            Msg.bar(p, "§c날개가 녹았어요!");
        }
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * 0.5); }

    @Override
    public void reset(Player p) { land(p, false); }
}
