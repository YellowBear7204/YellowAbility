package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.*;

/**
 * 다이달로스 (SS, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)을 미로에 가둠 (9×9칸, 높이 3칸, 출구 1곳, 8초). 빈 칸에만 생기고 부술 수 없음.
 * 나에게만 출구 방향이 보임. 끝나면 사라짐 (경기 복원 목록에도 들어감). 패시브: 낙하 피해 30% 감소
 */
public class Daedalus extends Ability {
    static final int SEC = 8, N = 9;

    public Daedalus() {
        super("daedalus", "다이달로스", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 55, SEC,
                "바라보는 적을 미로에 가둠 (최대 15칸, 8초 동안)\n- 미로: 9×9칸, 높이 3칸, 출구 1곳\n- 빈 칸·물·용암·풀 자리에만 생기고, 벽은 부술 수 없음\n- 나에게만 출구 방향이 보임\n- 끝나면 사라짐",
                "낙하 피해 30% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 15);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        Block feet = t.getLocation().getBlock();
        int ox = feet.getX() - 3, oz = feet.getZ() - 3, y = feet.getY();
        boolean[][] wall = new boolean[N][N];
        for (boolean[] r : wall) Arrays.fill(r, true);
        // 4×4 칸 미로 (칸 = 홀수 좌표), 대상이 (3,3) 칸에서 시작
        Random rnd = new Random();
        Deque<int[]> st = new ArrayDeque<>();
        boolean[][] seen = new boolean[4][4];
        st.push(new int[]{1, 1}); seen[1][1] = true; wall[3][3] = false;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!st.isEmpty()) {
            int[] c = st.peek();
            List<int[]> opts = new ArrayList<>();
            for (int[] d : dirs) { int nx = c[0] + d[0], nz = c[1] + d[1]; if (nx >= 0 && nz >= 0 && nx < 4 && nz < 4 && !seen[nx][nz]) opts.add(new int[]{nx, nz, d[0], d[1]}); }
            if (opts.isEmpty()) { st.pop(); continue; }
            int[] o = opts.get(rnd.nextInt(opts.size()));
            seen[o[0]][o[1]] = true;
            wall[c[0] * 2 + 1 + o[2]][c[1] * 2 + 1 + o[3]] = false;
            wall[o[0] * 2 + 1][o[1] * 2 + 1] = false;
            st.push(new int[]{o[0], o[1]});
        }
        // 출구: 바깥 벽 한 곳 (대상과 먼 쪽)
        int side = rnd.nextInt(4), k = rnd.nextInt(4) * 2 + 1;
        int[] exit = switch (side) { case 0 -> new int[]{0, k}; case 1 -> new int[]{N - 1, k}; case 2 -> new int[]{k, 0}; default -> new int[]{k, N - 1}; };
        wall[exit[0]][exit[1]] = false;
        Location c3 = new Location(t.getWorld(), ox + 3.5, y, oz + 3.5, t.getLocation().getYaw(), t.getLocation().getPitch());
        c3.setY(t.getLocation().getY()); t.teleport(c3); // 칸 한가운데로 (벽에 걸치지 않게)
        TempBlocks.Set set = new TempBlocks.Set();
        List<Entity> inside = new ArrayList<>(t.getWorld().getNearbyEntities(feet.getLocation().add(1.5, 1, 1.5), 6, 3, 6, e -> e instanceof LivingEntity));
        for (int x = 0; x < N; x++) for (int z = 0; z < N; z++) {
            if (!wall[x][z]) continue;
            for (int h = 0; h < 3; h++) {
                Block b = t.getWorld().getBlockAt(ox + x, y + h, oz + z);
                if (!b.getType().isAir() && !b.isLiquid() && b.getType() != Material.SHORT_GRASS && b.getType() != Material.TALL_GRASS) continue;
                boolean taken = false;
                for (Entity e : inside) if (e.getBoundingBox().overlaps(org.bukkit.util.BoundingBox.of(b))) { taken = true; break; }
                if (!taken) set.put(b, Material.MOSSY_STONE_BRICKS.createBlockData());
            }
        }
        if (set.size() == 0) return fail(p, "미로를 세울 빈 칸이 없어요");
        t.getWorld().playSound(c3, Sound.BLOCK_STONE_PLACE, 2f, 0.6f);
        Location ex = new Location(t.getWorld(), ox + exit[0] + 0.5, y + 1, oz + exit[1] + 0.5);
        Msg.bar(p, "§e미로의 출구가 반짝여요 (나에게만 보임)");
        repeat(p, 5, SEC * 4, i -> { p.spawnParticle(Particle.HAPPY_VILLAGER, ex, 6, 0.3, 0.6, 0.3, 0); return true; });
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { set.restore(); Fx.unstick(c3, 6); }, SEC * 20L);
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * 0.7); }
}
