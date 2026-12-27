package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import kr.yellowbear.yellowability.YellowAbility;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 닻 (S, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)을 5초 동안 닻으로 묶음, 묶인 자리에서 4칸 밖으로 못 나감 (순간이동도 막힘) */
public class Anchor extends Ability {
    static final int RANGE = 15, SEC = 5;
    static final double R = 4;
    record Tie(Location at, long until) {}
    static final Map<UUID, Tie> TIED = new HashMap<>();
    private static boolean listening;

    public Anchor() {
        super("anchor", "닻", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, SEC,
                "바라보는 적을 그 자리에 닻으로 묶음 (최대 " + RANGE + "칸, 5초 동안)\n- 묶인 자리에서 4칸 밖으로 나갈 수 없음 (순간이동도 막힘)",
                null);
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Chain(), plugin()); Fx.onClear(TIED::clear); } }

    /** 1.6.1: 최종 구역으로 옮기기 직전에 모두 풂 */
    public static void untieAll() { TIED.clear(); }

    static Tie tie(org.bukkit.entity.Entity e) { Tie t = TIED.get(e.getUniqueId()); return t != null && t.until() > System.currentTimeMillis() ? t : null; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, RANGE);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        double sec = SEC * Fx.factor(t, "root");
        if (sec <= 0) { fail(p, "묶을 수 없는 적이에요"); return true; }
        Location at = t.getLocation().clone();
        TIED.put(t.getUniqueId(), new Tie(at, System.currentTimeMillis() + (long) (sec * 1000)));
        p.getWorld().playSound(at, Sound.BLOCK_CHAIN_PLACE, 1.5f, 0.6f);
        repeat(p, 5, (int) (sec * 4), i -> {
            Tie now = tie(t);
            if (now == null || !t.isValid()) return false;
            for (int k = 0; k < 24; k++) { double a = Math.PI * 2 * k / 24; at.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, at.getX() + Math.cos(a) * R, at.getY() + 0.1, at.getZ() + Math.sin(a) * R, 1, 0, 0, 0, 0); }
            if (!(t instanceof Player) && t.getLocation().distanceSquared(at) > R * R) Fx.move(t, pull(at, t.getLocation()));
            return true;
        }, () -> { Tie now = TIED.get(t.getUniqueId()); if (now != null && now.at() == at) TIED.remove(t.getUniqueId()); }); // 1.6.5: 내가 죽거나 능력이 바뀌면 닻이 풀림
        return true;
    }

    /** 4칸 안쪽 끝으로 */
    static Location pull(Location c, Location to) {
        org.bukkit.util.Vector d = to.toVector().subtract(c.toVector()).setY(0);
        Location l = c.clone().add(d.normalize().multiply(R - 0.2));
        l.setY(Math.max(to.getY(), c.getY()));
        l.setYaw(to.getYaw()); l.setPitch(to.getPitch());
        return Fx.free(l);
    }

    static final class Chain implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onMove(PlayerMoveEvent e) {
            if (TIED.isEmpty() || e.getTo() == null) return;
            Tie t = tie(e.getPlayer());
            if (t == null || t.at().getWorld() != e.getTo().getWorld()) return;
            if (e.getPlayer().getGameMode() == org.bukkit.GameMode.SPECTATOR) { TIED.remove(e.getPlayer().getUniqueId()); return; } // 1.6.5: 탈락해 관전자가 되면 풀림
            if (YellowAbility.get().arena().outside(e.getFrom())) return; // 1.6.1: 자기장 밖에 있으면 안쪽으로 걸어 돌아갈 수 있게
            double dx = e.getTo().getX() - t.at().getX(), dz = e.getTo().getZ() - t.at().getZ();
            if (dx * dx + dz * dz <= R * R) return;
            Location back = e.getFrom().clone();
            back.setYaw(e.getTo().getYaw()); back.setPitch(e.getTo().getPitch());
            e.setTo(back);
        }

        /** 1.6.5: 묶인 사람이 죽으면 닻이 풀림 (다시 태어나도 옛 자리로 끌려가지 않게) */
        @EventHandler
        public void onDeath(org.bukkit.event.entity.PlayerDeathEvent e) { TIED.remove(e.getEntity().getUniqueId()); }

        /** 1.6.0: PlayerTeleportEvent 는 PlayerMoveEvent 처리기로 오지 않아 따로 막음 (엔더 진주·명령어·능력 순간이동) */
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onTeleport(PlayerTeleportEvent e) {
            if (TIED.isEmpty() || e.getTo() == null) return;
            // 1.6.1: 최종 구역·자기장·부활·관리자 이동(/tp 포함)은 막지 않음
            if (Fx.systemTeleporting() || e.getCause() == PlayerTeleportEvent.TeleportCause.COMMAND) { TIED.remove(e.getPlayer().getUniqueId()); return; } // 옮겨지면 닻이 풀림 (새 자리에 묶여 못 움직이지 않게)
            Tie t = tie(e.getPlayer());
            if (t == null || t.at().getWorld() != e.getTo().getWorld()) return;
            double dx = e.getTo().getX() - t.at().getX(), dz = e.getTo().getZ() - t.at().getZ();
            if (dx * dx + dz * dz > R * R) e.setCancelled(true);
        }
    }
}
