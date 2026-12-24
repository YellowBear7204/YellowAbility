package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 야스오 (A, 1.2.0): 앞으로 돌진 → 주변 적 피해 + 띄움 → 가장 먼 적 뒤로 이동, 2초 동안 공중에 멈춤 → 내리찍기.
 * 쓰는 동안 자신은 낙하 피해 없음.
 */
public class Yasuo extends Ability {
    static final double DASH = 8, RADIUS = 5, HIT = 4, SLAM = 8, LIFT = 1.1, BEHIND = 1.2;
    /** 돌진 틱, 띄운 뒤 멈추기까지 틱, 공중에 멈춰 있는 틱 */
    static final int DASH_TICKS = 4, RISE_TICKS = 8, HOLD_TICKS = 40;

    public Yasuo() {
        super("yasuo", "야스오", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 60, 0,
                "바라보는 방향으로 " + (int) DASH + "칸 돌진해(벽 앞에서 멈춤) 주변 " + (int) RADIUS + "칸 범위의 모든 적에게 피해 " + (int) HIT
                        + "를 입히며 공중으로 높게 띄움. 그 뒤 가장 멀리 있는 적의 뒤로 이동해 띄운 적들을 2초 동안 공중에 멈추게 한 후, 밑으로 내려찍으며 피해 " + (int) SLAM
                        + ". 돌진한 후 주변에 적이 없으면 그대로 끝",
                "능력 사용 중 낙하 피해 없음");
    }

    /** 낙하 피해를 막는 시각: 야스오 자신 */
    private final Map<UUID, Long> safe = new HashMap<>();
    /** 내리찍힌 적은 그 낙하로 추가 피해를 받지 않음 (피해는 정확히 8) */
    private static final Map<UUID, Long> SLAMMED = new HashMap<>();
    private static boolean listening;

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new FallGuard(), plugin()); }
        Location start = p.getLocation();
        Vector dir = start.getDirection().setY(0);
        if (dir.lengthSquared() < 1e-6) dir = new Vector(0, 0, 1);
        dir.normalize();
        // 벽 앞까지만 (발·머리 높이가 막히면 멈춤)
        double len = 0;
        for (double d = 0.25; d <= DASH; d += 0.25) {
            Block feet = start.clone().add(dir.clone().multiply(d)).getBlock();
            if (!feet.isPassable() || !feet.getRelative(0, 1, 0).isPassable()) break;
            len = d;
        }
        double reach = len;
        Vector step = dir.clone().multiply(reach / DASH_TICKS);
        safe.put(p.getUniqueId(), System.currentTimeMillis() + 10_000);
        p.getWorld().playSound(start, Sound.ENTITY_BREEZE_WIND_BURST, 1.2f, 1.3f);
        repeat(p, 1, DASH_TICKS + 1, i -> {
            if (i < DASH_TICKS) {
                Location to = p.getLocation().add(step);
                to.setYaw(start.getYaw()); to.setPitch(start.getPitch());
                p.teleport(to);
                p.setFallDistance(0);
                p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 0.5, 0), 6, 0.3, 0.2, 0.3, 0.02);
                return true;
            }
            strike(p);
            return false;
        });
        return true;
    }

    /** 돌진 끝: 주변 적에게 피해 + 띄움, 없으면 끝 */
    private void strike(Player p) {
        List<LivingEntity> caught = new ArrayList<>();
        for (LivingEntity t : enemies(p, RADIUS)) if (hurt(p, t, HIT)) caught.add(t);
        if (caught.isEmpty()) { safe.put(p.getUniqueId(), System.currentTimeMillis() + 3000); return; }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.4f, 0.7f);
        // 가장 멀리 있는 적 (띄우기 전 기준)
        LivingEntity far = caught.get(0);
        for (LivingEntity t : caught) if (t.getLocation().distanceSquared(p.getLocation()) > far.getLocation().distanceSquared(p.getLocation())) far = t;
        LivingEntity farthest = far;
        Bukkit.getScheduler().runTask(plugin(), () -> { for (LivingEntity t : caught) if (t.isValid()) t.setVelocity(new Vector(0, LIFT, 0)); }); // 맞은 넉백 뒤에 띄움
        Map<LivingEntity, Location> hold = new LinkedHashMap<>();
        Location[] me = {null};
        repeat(p, 1, RISE_TICKS + HOLD_TICKS + 1, i -> {
            if (i < RISE_TICKS) return true;
            if (i == RISE_TICKS) { // 꼭대기: 그 자리에 멈추고 가장 먼 적 뒤로
                for (LivingEntity t : caught) if (t.isValid() && !t.isDead()) hold.put(t, t.getLocation());
                if (hold.isEmpty()) return false;
                LivingEntity anchor = hold.containsKey(farthest) ? farthest : hold.keySet().iterator().next();
                me[0] = behind(anchor);
                p.teleport(me[0]); // 1.3.1: 그 적의 등을 바라보게 (뒤 pin 은 지금 시선을 유지)
                p.getWorld().playSound(me[0], Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.4f);
            }
            if (i < RISE_TICKS + HOLD_TICKS) { // 공중에 멈춤 (자신 포함)
                hold.entrySet().removeIf(en -> !en.getKey().isValid() || en.getKey().isDead() || (en.getKey() instanceof Player q && (q.getGameMode() == org.bukkit.GameMode.SPECTATOR || !hostile(p, q)))); // 1.3.1: 죽어 관전자가 된 사람은 놓아줌
                for (var en : hold.entrySet()) { pin(en.getKey(), en.getValue()); }
                if (i < RISE_TICKS + 6) { p.teleport(me[0]); p.setVelocity(new Vector()); p.setFallDistance(0); } else pin(p, me[0]); // 1.3.1: 처음 0.3초는 그 적의 등을 보게 고정 (Spigot 에서 예전 시선으로 돌아가지 않게)
                if (i % 5 == 0) for (Location l : hold.values()) l.getWorld().spawnParticle(Particle.CLOUD, l.clone().add(0, 1, 0), 3, 0.3, 0.3, 0.3, 0.01);
                return true;
            }
            // 내리찍기
            long until = System.currentTimeMillis() + 4000;
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.5f);
            for (LivingEntity t : hold.keySet()) {
                if (!t.isValid() || t.isDead() || (t instanceof Player q && q.getGameMode() == org.bukkit.GameMode.SPECTATOR)) continue;
                SLAMMED.put(t.getUniqueId(), until);
                hurt(p, t, SLAM);
                t.setFallDistance(0);
                t.setVelocity(new Vector(0, -2.5, 0));
                t.getWorld().spawnParticle(Particle.EXPLOSION, t.getLocation(), 2, 0.3, 0.3, 0.3, 0);
            }
            p.setVelocity(new Vector(0, -2.5, 0));
            safe.put(p.getUniqueId(), until);
            return false;
        });
    }

    /** 한 자리에 붙잡아 둠 (바라보는 방향은 그대로) */
    private static void pin(LivingEntity e, Location at) {
        Location l = at.clone();
        l.setYaw(e.getLocation().getYaw()); l.setPitch(e.getLocation().getPitch());
        e.setVelocity(new Vector());
        e.setFallDistance(0);
        e.teleport(l);
    }

    /** t 의 등 뒤 (같은 높이), t 를 바라봄 */
    private static Location behind(LivingEntity t) {
        Location tl = t.getLocation();
        Vector back = tl.getDirection().setY(0);
        if (back.lengthSquared() < 1e-6) back = new Vector(0, 0, 1);
        Location to = tl.clone().subtract(back.normalize().multiply(BEHIND));
        Block feet = to.getBlock();
        if (!feet.isPassable() || !feet.getRelative(0, 1, 0).isPassable()) to = tl.clone();
        Vector look = tl.toVector().subtract(to.toVector()).setY(0);
        to.setDirection(look.lengthSquared() < 1e-6 ? tl.getDirection() : look);
        return to;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && safe.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis()) e.setCancelled(true);
    }

    @Override
    public void forget(UUID u) { super.forget(u); safe.remove(u); }

    /** 내리찍힌 적의 낙하 피해를 없앰 (내리찍기 피해 8 만 받게) */
    static final class FallGuard implements Listener {
        @EventHandler(ignoreCancelled = true)
        public void onFall(EntityDamageEvent e) {
            if (e.getCause() != EntityDamageEvent.DamageCause.FALL) return;
            Long t = SLAMMED.get(e.getEntity().getUniqueId());
            if (t == null) return;
            if (t > System.currentTimeMillis()) e.setCancelled(true);
            SLAMMED.remove(e.getEntity().getUniqueId());
        }
    }
}
