package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * 1.1.1: TNT·크리퍼처럼 블록이 부서지고 아이템으로 떨어지는 폭발 (지뢰·폭발 화살).
 * 마크 폭발 계산처럼 사방으로 광선을 쏴서 블록 폭발 저항만큼 힘이 줄며, 힘이 남은 블록을 부숨.
 * 부서진 블록은 경기 끝에 복원되고(복원 목록에 기록), 떨어진 아이템은 경기 끝에 치움. 피해·넉백은 각 능력이 따로.
 */
final class Blast {
    private Blast() {}

    private static double[][] rays;

    /** 정육면체 겉면 16x16 격자 방향 (마크와 같음) */
    private static double[][] rays() {
        if (rays != null) return rays;
        List<double[]> l = new ArrayList<>();
        int n = 16;
        for (int x = 0; x < n; x++) for (int y = 0; y < n; y++) for (int z = 0; z < n; z++) {
            if (x != 0 && x != n - 1 && y != 0 && y != n - 1 && z != 0 && z != n - 1) continue;
            double dx = x / (n - 1.0) * 2 - 1, dy = y / (n - 1.0) * 2 - 1, dz = z / (n - 1.0) * 2 - 1, len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            l.add(new double[]{dx / len * 0.3, dy / len * 0.3, dz / len * 0.3});
        }
        return rays = l.toArray(new double[0][]);
    }

    /** c 를 중심으로 반경 radius 안에서 세기 power(TNT 4) 폭발로 블록을 부숨. 부순 블록 수 */
    static int blocks(kr.yellowbear.yellowability.YellowAbility plugin, Location c, double radius, float power) {
        World w = c.getWorld();
        int minY = w.getMinHeight(), maxY = w.getMaxHeight();
        var restore = plugin.restore();
        Random rnd = new Random();
        Set<Block> done = new HashSet<>();
        for (double[] d : rays()) {
            float left = power * (0.7f + rnd.nextFloat() * 0.6f);
            double x = c.getX(), y = c.getY(), z = c.getZ();
            while (left > 0) {
                if (y < minY || y >= maxY) break;
                double dx = x - c.getX(), dy = y - c.getY(), dz = z - c.getZ();
                if (dx * dx + dy * dy + dz * dz > radius * radius) break;
                Block b = w.getBlockAt((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
                Material m = b.getType();
                if (!m.isAir()) left -= (m.getBlastResistance() + 0.3f) * 0.3f;
                if (left > 0 && !m.isAir() && !b.isLiquid() && m.getHardness() >= 0 && !TempBlocks.isTemp(b) && done.add(b)) { // 1.6.5: 능력이 만든 임시 블록(미로 벽 등)은 안 부서짐
                    restore.recordWithNeighbours(b);
                    drop(b);
                    b.setType(Material.AIR, false);
                }
                x += d[0]; y += d[1]; z += d[2];
                left -= 0.22500001f;
            }
        }
        return done.size();
    }

    /** 블록과 상자 같은 보관함 내용물을 그 자리에 떨어뜨림 */
    static void drop(Block b) {
        if (kr.yellowbear.yellowability.YellowAbility.get().restore().trialNear(b)) return; // 1.6.8: 써 보기 중엔 떨구지 않음 (블록은 끝나면 되돌아와서 아이템이 늘어남)
        Location at = b.getLocation().add(0.5, 0.5, 0.5);
        if (b.getState() instanceof org.bukkit.block.Container box && !(b.getState() instanceof org.bukkit.block.ShulkerBox))
            for (ItemStack it : (box instanceof org.bukkit.block.Chest ch ? ch.getBlockInventory() : box.getInventory()).getContents()) if (it != null && !it.getType().isAir()) b.getWorld().dropItemNaturally(at, it.clone()); // 1.6.8: 큰 상자는 이 칸 몫만 (두 칸 다 부서질 때 두 번 떨구던 것)
        for (ItemStack it : b.getDrops()) b.getWorld().dropItemNaturally(at, it);
    }
}
