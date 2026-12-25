package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Spider;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 거미 (A, 1.1.1): 철괴 좌클릭 = 갈고리(바라보는 블록 쪽으로 날아감), 철괴 우클릭 = 바라보는 적 발밑에 3×3 거미줄 + 적만 공격하는 거미 소환.
 * 두 기술은 쿨타임 30초를 함께 씀. 패시브: 독에 걸리지 않음
 */
public class WebSpider extends Ability {
    /** 1.2.0: 낙하 피해를 이만큼만 받음 (0.3 = 70% 감소) */
    static final double FALL_TAKEN = 0.3;
    static final int HOOK_RANGE = 30, WEB_RANGE = 20, WEB_TICKS = 160, SPIDER_SEC = 20;

    public WebSpider() {
        super("spider", "거미", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "철괴 좌클릭: 갈고리로 날아감 (최대 " + HOOK_RANGE + "칸)\n- 바라보는 블록 쪽으로 몸이 끌려감\n철괴 우클릭: 바라보는 적에게 거미줄 (최대 " + WEB_RANGE + "칸)\n- 적 발밑에 3×3 거미줄, " + WEB_TICKS / 20 + "초 뒤 사라짐\n- 적만 무는 거미 1마리 " + SPIDER_SEC + "초 동안 소환\n- 두 기술은 쿨타임을 함께 씀",
                "독과 낙하에 강함\n- 독에 걸리지 않음\n- 낙하 피해 " + (int) Math.round((1 - FALL_TAKEN) * 100) + "% 감소");
    }

    @Override
    public boolean triggers(Trigger how) { return how == Trigger.RIGHT_CLICK || how == Trigger.LEFT_CLICK || how == Trigger.HIT; }

    @Override
    public String usage() { return "철괴 좌클릭 / 철괴 우클릭"; }

    private final Map<UUID, List<BlockState>> webs = new HashMap<>();
    /** 소환한 거미 → 주인 */
    private static final Map<UUID, UUID> OWNER = new HashMap<>();
    private static boolean listening;

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Trigger how = usedBy();
        return how == Trigger.LEFT_CLICK || how == Trigger.HIT ? hook(p) : web(p, target);
    }

    /** 좌클릭: 갈고리 (예전 갈고리 능력 그대로) */
    private boolean hook(Player p) {
        Location eye = p.getEyeLocation();
        RayTraceResult r = p.getWorld().rayTraceBlocks(eye, eye.getDirection(), HOOK_RANGE, FluidCollisionMode.NEVER, true);
        if (r == null) return fail(p, HOOK_RANGE + "칸 안에 바라보는 블록이 없어요");
        Vector d = r.getHitPosition().subtract(eye.toVector());
        double len = d.length();
        if (len < 0.1) return fail(p, "너무 가까워요");
        for (double i = 1; i < len; i += 0.7)
            p.getWorld().spawnParticle(Particle.CRIT, eye.clone().add(d.clone().normalize().multiply(i)), 1, 0, 0, 0, 0);
        p.setVelocity(d.normalize().multiply(Math.min(2.4, 0.5 + len * 0.09)).add(new Vector(0, 0.3, 0)));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1f, 0.7f);
        return true;
    }

    /** 우클릭: 적 발밑 3×3 거미줄 + 거미 소환 */
    private boolean web(Player p, LivingEntity target) {
        LivingEntity t = aim(p, target, WEB_RANGE);
        if (t == null) return fail(p, WEB_RANGE + "칸 안에 바라보는 적이 없어요");
        if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Guard(), plugin()); }
        Block c = t.getLocation().getBlock();
        List<BlockState> mine = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            Block b = c.getRelative(dx, 0, dz);
            if (!b.isEmpty() && b.getType() != Material.SHORT_GRASS && b.getType() != Material.SNOW) continue;
            BlockState before = b.getState();
            plugin().restore().record(b); // 경기 후 복원 대상
            b.setType(Material.COBWEB, false);
            mine.add(before);
        }
        webs.computeIfAbsent(p.getUniqueId(), k -> new ArrayList<>()).addAll(mine);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            List<BlockState> l = webs.get(p.getUniqueId());
            for (BlockState s : mine) if (l != null && l.remove(s)) undo(s);
        }, WEB_TICKS);
        Location at = t.getLocation();
        Spider sp = track(p, at.getWorld().spawn(at, Spider.class, s -> {
            s.setPersistent(false);
            s.setRemoveWhenFarAway(false);
            s.setCustomName("§f" + p.getName() + "의 거미");
            s.setCustomNameVisible(true);
        }));
        OWNER.put(sp.getUniqueId(), p.getUniqueId());
        at.getWorld().playSound(at, Sound.ENTITY_SPIDER_AMBIENT, 1.2f, 1.2f);
        repeat(p, 10, SPIDER_SEC * 2 + 1, i -> {
            if (i == SPIDER_SEC * 2 || !sp.isValid()) { OWNER.remove(sp.getUniqueId()); sp.remove(); return false; }
            LivingEntity best = null;
            double near = 17;
            for (LivingEntity e : enemies(p, sp.getLocation(), 16)) {
                if (OWNER.containsKey(e.getUniqueId())) continue;
                double d = e.getLocation().distance(sp.getLocation());
                if (d < near) { near = d; best = e; }
            }
            sp.setTarget(best); // 주인·같은 팀·관전자는 물지 않게 계속 다시 정함
            return true;
        });
        return true;
    }

    private static void undo(BlockState s) { if (s.getBlock().getType() == Material.COBWEB) s.update(true, false); }

    /** 소환한 거미는 주인·같은 팀을 노리거나 때리지 않음 */
    final class Guard implements Listener {
        @EventHandler(ignoreCancelled = true)
        public void onTarget(EntityTargetEvent e) {
            UUID o = OWNER.get(e.getEntity().getUniqueId());
            if (o == null || e.getTarget() == null) return;
            Player p = Bukkit.getPlayer(o);
            if (p == null || !hostile(p, e.getTarget())) e.setCancelled(true);
        }

        @EventHandler(ignoreCancelled = true)
        public void onBite(EntityDamageByEntityEvent e) {
            UUID o = OWNER.get(e.getDamager().getUniqueId());
            if (o == null) return;
            Player p = Bukkit.getPlayer(o);
            if (p == null || !hostile(p, e.getEntity())) e.setCancelled(true);
        }
    }

    @Override
    public void forget(UUID u) {
        super.forget(u);
        List<BlockState> l = webs.remove(u);
        if (l != null) l.forEach(WebSpider::undo);
        OWNER.values().removeIf(u::equals);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { // 1.2.0: 낙하 피해 70% 감소
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * FALL_TAKEN);
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.POISON); }
}
