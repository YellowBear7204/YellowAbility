package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** 빙의 (SS, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)의 몸속에 3초 동안 숨음 (나는 안 보이고 피해 안 받음, 그 적을 따라다님). 나올 때 그 적에게 피해 8 */
public class Possession extends Ability {
    static final int RANGE = 15, SEC = 3;
    static final Set<UUID> INSIDE = new HashSet<>();

    public Possession() {
        super("possession", "빙의", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 50, SEC,
                "바라보는 적의 몸속에 숨음 (최대 " + RANGE + "칸, 3초 동안)\n- 그동안 나는 안 보이고 피해를 받지 않음 (그 적을 따라다님)\n- 나올 때 그 적에게 피해 8",
                null);
        Fx.onClear(() -> { for (UUID u : new HashSet<>(INSIDE)) { Player q = Bukkit.getPlayer(u); if (q != null) out(q, null); } INSIDE.clear(); });
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, RANGE);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        INSIDE.add(p.getUniqueId());
        Fx.safe(p, SEC + 0.2);
        Fx.disarm(p, SEC);
        p.setCollidable(false);
        for (Player v : Bukkit.getOnlinePlayers()) if (v != p) v.hidePlayer(plugin(), p);
        p.getWorld().spawnParticle(Particle.SOUL, p.getLocation().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.02);
        p.getWorld().playSound(t.getLocation(), Sound.ENTITY_VEX_CHARGE, 1.5f, 0.6f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (INSIDE.contains(p.getUniqueId())) out(p, null); }, SEC * 20L + 5); // 중간에 끊겨도 나옴
        repeat(p, 1, SEC * 20 + 1, i -> {
            if (!INSIDE.contains(p.getUniqueId())) return false;
            boolean lost = !t.isValid() || t.isDead() || t.getWorld() != p.getWorld();
            if (lost || i >= SEC * 20) { out(p, lost ? null : t); return false; }
            Location l = t.getLocation().clone(); l.setYaw(p.getLocation().getYaw()); l.setPitch(p.getLocation().getPitch());
            if (p.getLocation().distanceSquared(l) > 0.01) p.teleport(l);
            p.setFallDistance(0);
            return true;
        });
        return true;
    }

    /** 몸 밖으로: 그 적 뒤쪽 빈 곳, 블록 속이면 가장 가까운 빈 곳 */
    void out(Player p, LivingEntity t) {
        if (!INSIDE.remove(p.getUniqueId())) return;
        Fx.unsafe(p);
        p.setCollidable(true);
        for (Player v : Bukkit.getOnlinePlayers()) if (v != p) v.showPlayer(plugin(), p);
        Location at = p.getLocation();
        if (t != null) at = t.getLocation().clone().subtract(t.getLocation().getDirection().setY(0).normalize().multiply(1.2));
        Location to = Fx.free(at);
        to.setYaw(p.getLocation().getYaw()); to.setPitch(p.getLocation().getPitch());
        p.teleport(to);
        p.getWorld().spawnParticle(Particle.SOUL, p.getLocation().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.02);
        if (t != null) hurt(p, t, 8);
    }

    @Override
    public void reset(Player p) { out(p, null); }
}
