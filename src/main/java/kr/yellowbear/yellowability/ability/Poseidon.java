package kr.yellowbear.yellowability.ability;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

/** 포세이돈 (L): 철괴 = 해일, 1.3.2 금괴 = 물 경기장 (쿨타임 따로) */
public class Poseidon extends Ability {
    static final int ARENA_COOL = 60, ARENA_SEC = 10, PULL = 10, SIZE = 14, HALF = SIZE / 2;
    static final double WATER_SPEED = 0.3, FOE_SLOW = 0.25;
    static final String SWIM = "poseidon_swim", FOE = "poseidon_foe";

    public Poseidon() {
        super("poseidon", "포세이돈", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 45, 0,
                "철괴 우클릭: 앞으로 해일을 날림\n- 맞은 적: 피해 12 + 밀려남 + 구속 II 3초\n- 크기: 너비 5칸, 길이 12칸, 높이 3칸\n- 벽은 통과하지 못함\n금괴 우클릭: 물 경기장을 세움 (10초 동안)\n- 10칸 안의 보이는 적과 나를 안으로 옮김\n- 자기장에 걸치는 곳에서는 세울 수 없음\n- 유리 14×14, 안쪽 12×12×5칸은 모두 물\n- 나: 저항 I\n- 적: 구속 I + 이동 속도 25% 감소\n- 끝나면 원래 블록으로 돌아감\n- 두 기술은 쿨타임을 따로 씀",
                "수중 호흡과 돌고래의 가호가 항상 걸려 있음\n- 비가 오면 힘 I\n- 물 안에서 이동 속도 30% 증가");
    }

    @Override
    public String usage() { return "철괴 우클릭 / 금괴 우클릭"; }
    @Override
    public int goldCooldown() { return ARENA_COOL; }
    @Override
    public int goldDuration() { return ARENA_SEC; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location c = p.getLocation();
        double yaw = Math.toRadians(c.getYaw());
        Vector look = new Vector(-Math.sin(yaw), 0, Math.cos(yaw)), side = new Vector(Math.cos(yaw), 0, Math.sin(yaw));
        World world = c.getWorld();
        world.playSound(c, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.5f, 0.6f); // 해일 소리 (주변도 들림)
        world.playSound(c, Sound.ENTITY_GENERIC_SPLASH, 1.5f, 0.7f);
        Set<UUID> hitOnce = new HashSet<>();
        List<List<Block>> rows = new ArrayList<>();
        // 너비 방향 세부 줄(0.4칸 간격) × 높이 3층: 블록·벽에 닿은 줄·층은 거기서 멈춤 (블록은 통과 못 함)
        int lanes = 14;
        boolean[][] stopped = new boolean[lanes][3];
        repeat(p, 2, 13, i -> { // 약 1초 동안 한 줄씩 나아감 (12줄 + 마지막에 치우기)
            if (rows.size() >= 2) for (Block b : rows.remove(0)) TideWater.take(b); // 지나간 줄은 바로 치움 (두 줄 두께)
            if (i >= 12) { for (List<Block> r : rows) for (Block b : r) TideWater.take(b); rows.clear(); return true; }
            Location w = c.clone().add(look.clone().multiply(i + 1));
            List<Block> row = new ArrayList<>();
            // 바라보는 방향 그대로(대각선 포함). 반 칸 간격으로 훑어서 대각선에서도 빈틈 없이 채움
            for (double fw = i + 0.5; fw < i + 1.5; fw += 0.4) for (int ln = 0; ln < lanes; ln++) {
                Location col = c.clone().add(look.clone().multiply(fw)).add(side.clone().multiply(-2.5 + ln * 5.0 / (lanes - 1)));
                for (int h = 0; h < 3; h++) {
                    if (stopped[ln][h]) continue;
                    Block b = world.getBlockAt(col.getBlockX(), c.getBlockY() + h, col.getBlockZ()); // 바닥 위에서만 (아래로 안 내려감)
                    if (TideWater.put(b)) { if (!row.contains(b)) row.add(b); } else stopped[ln][h] = true; // 블록·벽·자기장 밖이면 이 줄·층은 멈춤
                }
            }
            rows.add(row);
            Set<Block> wet = new HashSet<>(); for (List<Block> rw : rows) wet.addAll(rw);
            if (i % 3 == 0) world.playSound(w, Sound.BLOCK_WATER_AMBIENT, 1.2f, 1.4f);
            for (double k = -2.5; k <= 2.5; k += 0.5) w.getWorld().spawnParticle(Particle.SPLASH, w.clone().add(side.clone().multiply(k)).add(0, 0.8, 0), 10, 0.2, 0.7, 0.2, 0.1);
            for (double k = -2.5; k <= 2.5; k++) w.getWorld().spawnParticle(Particle.BUBBLE_POP, w.clone().add(side.clone().multiply(k)).add(0, 1.2, 0), 4, 0.2, 0.5, 0.2, 0.05);
            for (LivingEntity t : enemies(p, c, 16)) {
                // 물이 실제로 닿은 칸에 있는 적만 (벽 뒤 적은 안 맞음)
                if (!wet.contains(t.getLocation().getBlock()) && !wet.contains(t.getEyeLocation().getBlock())) continue;
                if (!hitOnce.add(t.getUniqueId())) continue;
                if (!hurt(p, t, 12)) continue;
                world.playSound(t.getLocation(), Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.2f, 1f); // 맞은 적 물소리
                shove(p, t, look.clone().multiply(1.9).setY(0.6)); // 해일 방향으로, 조금 위로
                effect(t, PotionEffectType.SLOWNESS, 3, 2);
            }
            return true;
        });
        // 능력을 잃거나 죽어서 중간에 멈춰도 물이 남지 않게
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), () -> { for (List<Block> r : rows) for (Block b : r) TideWater.take(b); rows.clear(); }, 40L);
        return true;
    }

    /** 지금 세운 물 경기장 (쓴 사람 → 블록) */
    private final Map<UUID, TempBlocks.Set> arenas = new HashMap<>();
    private final Map<UUID, org.bukkit.Location> mids = new HashMap<>(); // 1.6.5
    private final Map<UUID, Set<UUID>> slowed = new HashMap<>();

    /** 금괴 우클릭 (1.4.1): 14×14 경기장, 유리 벽 한 겹 + 안쪽 12×12×5 모두 물, 주변 10칸 적과 나를 물 안으로 */
    @Override
    public boolean useGold(Player p) {
        if (!holds(p)) return false;
        clearArena(p);
        World w = p.getWorld();
        int x0 = p.getLocation().getBlockX() - HALF, y0 = p.getLocation().getBlockY() - 1, z0 = p.getLocation().getBlockZ() - HALF; // 1.4.1: 바깥 14×14, 바닥은 발밑 칸
        if (y0 + 6 >= w.getMaxHeight()) return fail(p, "여기서는 경기장을 세울 수 없어요");
        // 1.6.1: 경기장이 자기장 밖에 걸치면 세우지 않음
        var ar = plugin().arena();
        for (int[] c : new int[][]{{0, 0}, {SIZE - 1, 0}, {0, SIZE - 1}, {SIZE - 1, SIZE - 1}})
            if (ar.outside(new Location(w, x0 + c[0] + 0.5, y0 + 1, z0 + c[1] + 0.5))) return fail(p, "자기장에 걸쳐서 여기서는 경기장을 세울 수 없어요");
        TempBlocks.Set s = new TempBlocks.Set();
        var glass = Material.GLASS.createBlockData(); var water = Material.WATER.createBlockData(); var air = Material.AIR.createBlockData();
        for (int dx = 0; dx < SIZE; dx++) for (int dz = 0; dz < SIZE; dz++) for (int dy = 0; dy <= 6; dy++) {
            Block b = w.getBlockAt(x0 + dx, y0 + dy, z0 + dz);
            boolean shell = dx == 0 || dx == SIZE - 1 || dz == 0 || dz == SIZE - 1 || dy == 0 || dy == 6; // 1.4.1: 유리 벽 한 겹 + 바닥·천장
            boolean wet = !shell; // 1.4.1: 안쪽 12×12 를 바닥 유리 위부터 천장 유리 아래까지 모두 물 (공기 칸 없음)
            s.put(b, shell ? glass : wet ? water : air);
        }
        arenas.put(p.getUniqueId(), s);
        mids.put(p.getUniqueId(), new org.bukkit.Location(w, x0 + SIZE / 2.0, y0 + 3, z0 + SIZE / 2.0));
        // 물 안으로 옮김: 나는 가운데, 적은 그 둘레
        Location mid = new Location(w, x0 + (double) HALF, y0 + 1, z0 + (double) HALF, p.getLocation().getYaw(), p.getLocation().getPitch());
        List<LivingEntity> foes = new java.util.ArrayList<>(enemies(p, PULL));
        foes.removeIf(t -> !p.hasLineOfSight(t)); // 1.6.1: 벽 너머 적은 끌어오지 않음
        p.teleport(mid); p.setFallDistance(0);
        int k = 0;
        for (LivingEntity t : foes) {
            double a = Math.PI * 2 * k++ / Math.max(1, foes.size());
            Fx.move(t, new Location(w, mid.getX() + Math.cos(a) * 4, y0 + 1, mid.getZ() + Math.sin(a) * 4, t.getLocation().getYaw(), t.getLocation().getPitch()));
            t.setFallDistance(0);
        }
        w.playSound(mid, Sound.ITEM_TRIDENT_THUNDER, 1.2f, 0.8f);
        w.playSound(mid, Sound.ENTITY_GENERIC_SPLASH, 1.5f, 0.6f);
        Set<UUID> mine = slowed.computeIfAbsent(p.getUniqueId(), x -> new HashSet<>());
        int[] n = {0};
        org.bukkit.scheduler.BukkitTask[] task = new org.bukkit.scheduler.BukkitTask[1];
        task[0] = org.bukkit.Bukkit.getScheduler().runTaskTimer(plugin(), () -> {
            if (arenas.get(p.getUniqueId()) != s || n[0]++ >= ARENA_SEC * 10 || !holds(p) || p.isDead()) { task[0].cancel(); if (arenas.get(p.getUniqueId()) == s) clearArena(p); return; }
            if (s.contains(p.getLocation().getBlock()) && p.getLocation().getBlock().getType() == Material.WATER) buff(p, PotionEffectType.RESISTANCE, 1, 1);
            Set<UUID> now = new HashSet<>();
            for (LivingEntity t : enemies(p, 16)) {
                Block b = t.getLocation().getBlock();
                if (!s.contains(b) || b.getType() != Material.WATER) continue;
                now.add(t.getUniqueId());
                Fx.effectFrom("poseidon", t, PotionEffectType.SLOWNESS, 1, 1); // 1.6.6
                Attrs.add(t, Attribute.GENERIC_MOVEMENT_SPEED, FOE, -FOE_SLOW, org.bukkit.attribute.AttributeModifier.Operation.MULTIPLY_SCALAR_1);
            }
            for (UUID u : new ArrayList<>(mine)) if (!now.contains(u)) { unslow(u); mine.remove(u); }
            mine.addAll(now);
        }, 2L, 2L);
        return true;
    }

    private static void unslow(UUID u) {
        var e = org.bukkit.Bukkit.getEntity(u);
        if (e instanceof LivingEntity t) { Attrs.remove(t, Attribute.GENERIC_MOVEMENT_SPEED, FOE); Fx.clearEffect("poseidon", t, PotionEffectType.SLOWNESS); } // 1.6.6: 다른 사람이 건 구속은 그대로
    }

    private void clearArena(Player p) {
        TempBlocks.Set s = arenas.remove(p.getUniqueId());
        if (s != null) s.restore();
        org.bukkit.Location mid = mids.remove(p.getUniqueId());
        if (s != null && mid != null) Fx.unstick(mid, SIZE / 2.0 + 1); // 1.6.5: 물이 빠지며 돌아온 블록에 낀 사람을 빼냄 (방벽·함정과 같게)
        Set<UUID> m = slowed.remove(p.getUniqueId());
        if (m != null) for (UUID u : m) unslow(u);
    }

    @Override
    public void reset(Player p) { clearArena(p); Attrs.remove(p, Attribute.GENERIC_MOVEMENT_SPEED, SWIM); }

    @Override
    public Map<PotionEffectType, Integer> constant() { return Map.of(PotionEffectType.WATER_BREATHING, 1, PotionEffectType.DOLPHINS_GRACE, 1); }

    @Override
    public void onSecond(Player p, long sec) {
        if (p.getWorld().hasStorm()) buff(p, PotionEffectType.STRENGTH, 1.5, 1);
        // 1.3.2 패시브: 물 안에서 이동 속도 +40%
        if (p.isInWater()) Attrs.add(p, Attribute.GENERIC_MOVEMENT_SPEED, SWIM, WATER_SPEED, org.bukkit.attribute.AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        else Attrs.remove(p, Attribute.GENERIC_MOVEMENT_SPEED, SWIM);
    }
}
