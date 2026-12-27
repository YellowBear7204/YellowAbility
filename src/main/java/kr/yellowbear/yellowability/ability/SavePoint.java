package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 세이브 포인트 (GOD, 1.6.0): 철괴 우클릭 = 위치·체력 저장, 10초 뒤 자동으로 불러옴. 그 사이 죽어도 저장 상태로 되살아남. 다시 우클릭하면 바로 불러옴 */
public class SavePoint extends Ability {
    static final int SEC = 10;
    record Save(Location at, double health, long id) {}
    private final Map<UUID, Save> saves = new HashMap<>();

    public SavePoint() {
        super("savepoint", "세이브 포인트", Grade.GOD, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 120, SEC,
                "지금의 위치와 체력을 저장함 (10초 뒤 자동으로 불러옴)\n- 그 사이 죽어도 저장한 상태로 되살아남\n- 다시 우클릭하면 바로 불러옴",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        long id = System.nanoTime();
        saves.put(p.getUniqueId(), new Save(p.getLocation().clone(), p.getHealth(), id));
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 1f, 1.2f);
        Msg.bar(p, "§a저장했어요. 다시 우클릭하면 바로 불러와요.");
        repeat(p, 10, SEC * 2 + 1, i -> {
            Save s = saves.get(p.getUniqueId());
            if (s == null || s.id() != id) return false;
            s.at().getWorld().spawnParticle(Particle.END_ROD, s.at().clone().add(0, 1, 0), 3, 0.2, 0.5, 0.2, 0);
            if (i < SEC * 2) return true;
            load(p);
            return false;
        });
        return true;
    }

    @Override
    public boolean recast(Player p) {
        if (!saves.containsKey(p.getUniqueId())) return false;
        load(p);
        return true;
    }

    private void load(Player p) {
        Save s = saves.remove(p.getUniqueId());
        if (s == null || !p.isValid()) return;
        p.setFallDistance(0);
        p.setFireTicks(0);
        p.teleport(Fx.free(s.at()));
        double to = Math.max(0.5, Math.min(maxHealth(p), s.health()));
        if (to > p.getHealth() && Fx.noHeal(p)) to = p.getHealth(); // 1.6.5: 회복 불가 상태면 올라가지 않음
        p.setHealth(to);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1f, 1.4f);
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.05);
        Msg.bar(p, "§a저장한 곳으로 돌아왔어요.");
    }

    @Override
    public void onFatal(Player p, EntityDamageEvent e) {
        if (e.isCancelled() || !saves.containsKey(p.getUniqueId())) return;
        e.setCancelled(true);
        p.setNoDamageTicks(20);
        load(p);
    }

    @Override
    public void reset(Player p) { saves.remove(p.getUniqueId()); }
}
