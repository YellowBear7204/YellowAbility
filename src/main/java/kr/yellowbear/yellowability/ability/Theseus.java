package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 테세우스 (B, 1.6.0): 철괴 우클릭 = 서 있는 곳에 실타래 (60초), 다시 우클릭하면 그 자리로 돌아감 (거리 상관없음) */
public class Theseus extends Ability {
    record Thread(Location at, long until) {}
    private final Map<UUID, Thread> tie = new HashMap<>();

    public Theseus() {
        super("theseus", "테세우스", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 40, 0,
                "서 있는 곳에 실타래를 묶어 둠 (60초 동안)\n- 다시 우클릭하면 그 자리로 돌아감 (거리 상관없음)",
                null);
    }

    @Override
    public String usage() { return "철괴 우클릭 (표시) → 다시 우클릭 (돌아가기)"; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        tie.put(p.getUniqueId(), new Thread(p.getLocation().clone(), System.currentTimeMillis() + 60_000));
        p.playSound(p.getLocation(), Sound.BLOCK_WOOL_PLACE, 1.5f, 1f);
        Msg.bar(p, "§e실타래를 묶었어요. 60초 안에 다시 우클릭하면 돌아와요");
        return true;
    }

    @Override
    public boolean recast(Player p) {
        Thread t = tie.remove(p.getUniqueId());
        if (t == null || t.until() < System.currentTimeMillis() || t.at().getWorld() == null) return false;
        Location to = Fx.free(t.at().clone());
        to.setYaw(p.getLocation().getYaw()); to.setPitch(p.getLocation().getPitch());
        p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.02);
        p.teleport(to);
        p.setFallDistance(0);
        p.getWorld().playSound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
        return true;
    }

    @Override
    public void reset(Player p) { tie.remove(p.getUniqueId()); }
}
