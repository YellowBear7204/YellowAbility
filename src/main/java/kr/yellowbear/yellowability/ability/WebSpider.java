package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 거미 (A, 1.5.0 새로 만듦): 철괴 우클릭 = 거미줄 (20칸, 맞은 적 발밑에 거미줄 1칸, 5초), 철괴 좌클릭 = 덮치기 (8칸, 부딪힌 적 피해 3 + 독 I 4초, 거미줄에 걸린 적이면 피해 6).
 * 두 기술은 쿨타임을 따로 씀 (거미줄 35초, 덮치기 25초).
 * 패시브: 벽에 붙어 앞으로 가면 벽을 탐, 벽에서 웅크리면 매달림, 거미줄에 걸리지 않음(누가 놓았든), 독에 안 걸림, 낙하 피해 50% 감소
 */
public class WebSpider extends Ability {
    static final double FALL_TAKEN = 0.5, POUNCE = 3, WEBBED = 6;
    static final int WEB_RANGE = 20, WEB_TICKS = 100, POUNCE_RANGE = 8;
    private final Map<UUID, List<BlockState>> webs = new HashMap<>();
    /** 거미줄을 맞은 적 → 그 거미줄 블록 */
    private final Map<UUID, Block> stuck = new HashMap<>();
    /** 이 거미에게 공기로 보여 준 거미줄 (거미줄에 걸리지 않게) */
    private final Map<UUID, Set<Block>> faked = new HashMap<>();

    public WebSpider() {
        super("spider", "거미", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 35, 0,
                "철괴 우클릭: 거미줄을 쏨 (최대 " + WEB_RANGE + "칸)\n- 맞은 적: 발밑에 거미줄 1칸, 5초 뒤 사라짐\n철괴 좌클릭: 바라보는 쪽으로 덮침 (최대 " + POUNCE_RANGE + "칸)\n- 부딪힌 적: 피해 3 + 독 I 4초\n- 거미줄에 걸린 적: 피해 6 + 독 I 4초\n- 두 기술은 쿨타임을 따로 씀",
                "벽에 붙어 앞으로 가면 벽을 타고 오름\n- 벽에서 웅크리면 그 자리에 매달림\n- 거미줄에 걸리지 않음\n- 독에 걸리지 않음\n- 낙하 피해 50% 감소");
    }

    @Override public String usage() { return "철괴 좌클릭 / 철괴 우클릭"; }
    @Override public Trigger secondTrigger() { return Trigger.LEFT_CLICK; }
    @Override public int goldCooldown() { return 25; }
    @Override public String firstLabel() { return "거미줄"; }
    @Override public String secondLabel() { return "덮치기"; }

    @Override
    public void onGain(Player p) { tick(1, this::climb); tick(4, this::unstick); }

    // ---- 우클릭: 거미줄 ----
    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, WEB_RANGE);
        if (t == null) return fail(p, WEB_RANGE + "칸 안에 바라보는 적이 없어요");
        Location eye = p.getEyeLocation();
        Vector d = t.getLocation().add(0, 1, 0).toVector().subtract(eye.toVector());
        for (double i = 1; i < d.length(); i += 0.6) p.getWorld().spawnParticle(Particle.ITEM_SNOWBALL, eye.clone().add(d.clone().normalize().multiply(i)), 1, 0, 0, 0, 0);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_SPIDER_AMBIENT, 1.2f, 1.4f);
        Block b = t.getLocation().getBlock();
        if (!b.isEmpty() && b.getType() != Material.SHORT_GRASS && b.getType() != Material.SNOW && b.getType() != Material.COBWEB) return true;
        if (b.getType() != Material.COBWEB) {
            BlockState before = b.getState();
            plugin().restore().record(b); // 경기 후 복원 대상
            b.setType(Material.COBWEB, false);
            webs.computeIfAbsent(p.getUniqueId(), k -> new ArrayList<>()).add(before);
            Bukkit.getScheduler().runTaskLater(plugin(), () -> {
                List<BlockState> l = webs.get(p.getUniqueId());
                if (l != null && l.remove(before)) undo(before);
            }, WEB_TICKS);
        }
        stuck.put(t.getUniqueId(), b);
        return true;
    }

    private static void undo(BlockState s) { if (s.getBlock().getType() == Material.COBWEB) s.update(true, false); }

    /** 거미줄에 걸린 적인지 (내가 맞힌 거미줄이 아직 있고 그 안에 있음, 또는 지금 거미줄 안) */
    private boolean webbed(LivingEntity t) {
        Block b = stuck.get(t.getUniqueId());
        if (b != null && b.getType() == Material.COBWEB && t.getLocation().getBlock().equals(b)) return true;
        return t.getLocation().getBlock().getType() == Material.COBWEB || t.getEyeLocation().getBlock().getType() == Material.COBWEB;
    }

    // ---- 좌클릭: 덮치기 ----
    @Override
    public boolean useGold(Player p) {
        Vector dir = p.getLocation().getDirection();
        p.setVelocity(dir.clone().multiply(1.6).setY(Math.max(0.35, dir.getY() * 1.6)));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_SPIDER_STEP, 1.5f, 0.8f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_SPIDER_HURT, 0.8f, 1.6f);
        Location from = p.getLocation();
        repeat(p, 1, 20, i -> {
            if (p.getLocation().distanceSquared(from) > POUNCE_RANGE * POUNCE_RANGE) return false;
            for (LivingEntity t : enemies(p, p.getLocation().add(0, 0.9, 0), 1.5)) {
                boolean web = webbed(t);
                if (!hurt(p, t, web ? WEBBED : POUNCE)) continue;
                effect(t, PotionEffectType.POISON, 4, 1);
                t.getWorld().playSound(t.getLocation(), Sound.ENTITY_SPIDER_DEATH, 0.8f, 1.6f);
                p.setVelocity(new Vector(0, 0.1, 0));
                return false;
            }
            return i < 8 || !p.isOnGround(); // 렉으로 늦게 뜨는 경우도 0.4초는 기다림
        });
        return true;
    }

    // ---- 패시브: 벽 타기·매달리기 ----
    private void climb(Player p) {
        if (p.isFlying() || p.isGliding() || p.isInsideVehicle() || inWater(p)) return;
        Vector look = p.getLocation().getDirection().setY(0);
        if (look.lengthSquared() < 0.01) return;
        look.normalize();
        BlockFace face = face(look);
        Block feet = p.getLocation().getBlock(), head = p.getEyeLocation().getBlock();
        Location l = p.getLocation();
        double edge = switch (face) { // 그 방향 벽까지 거리
            case EAST -> Math.ceil(l.getX()) - l.getX();
            case WEST -> l.getX() - Math.floor(l.getX());
            case SOUTH -> Math.ceil(l.getZ()) - l.getZ();
            default -> l.getZ() - Math.floor(l.getZ());
        };
        boolean wall = edge < 0.45 && (solid(feet.getRelative(face)) || solid(head.getRelative(face)));
        if (!wall) return;
        if (p.isSneaking()) { // 매달림
            if (!p.isOnGround()) { p.setVelocity(new Vector(0, 0, 0)); p.setFallDistance(0); }
            return;
        }
        if (p.getLocation().getPitch() > 60) return; // 아래를 보면 오르지 않음
        Vector v = p.getVelocity();
        p.setVelocity(new Vector(v.getX(), 0.22, v.getZ()));
        p.setFallDistance(0);
    }

    private static boolean solid(Block b) { return b.getType().isSolid() && b.getType() != Material.COBWEB; }

    private static BlockFace face(Vector v) {
        if (Math.abs(v.getX()) > Math.abs(v.getZ())) return v.getX() > 0 ? BlockFace.EAST : BlockFace.WEST;
        return v.getZ() > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
    }

    // ---- 패시브: 거미줄에 걸리지 않음 (가까운 거미줄을 이 거미에게만 공기로 보여 줘서 지나가게) ----
    private void unstick(Player p) {
        Set<Block> now = new HashSet<>();
        Block c = p.getLocation().getBlock();
        for (int dx = -2; dx <= 2; dx++) for (int dy = -1; dy <= 2; dy++) for (int dz = -2; dz <= 2; dz++) {
            Block b = c.getRelative(dx, dy, dz);
            if (b.getType() == Material.COBWEB) now.add(b);
        }
        Set<Block> before = faked.computeIfAbsent(p.getUniqueId(), k -> new HashSet<>());
        for (Block b : now) if (!before.contains(b)) p.sendBlockChange(b.getLocation(), Material.AIR.createBlockData());
        for (Block b : before) if (!now.contains(b)) p.sendBlockChange(b.getLocation(), b.getBlockData());
        before.clear();
        before.addAll(now);
    }

    @Override
    public void forget(UUID u) {
        super.forget(u);
        List<BlockState> l = webs.remove(u);
        if (l != null) l.forEach(WebSpider::undo);
        Set<Block> f = faked.remove(u);
        Player p = Bukkit.getPlayer(u);
        if (f != null && p != null) for (Block b : f) p.sendBlockChange(b.getLocation(), b.getBlockData());
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * FALL_TAKEN);
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.POISON); }
}
