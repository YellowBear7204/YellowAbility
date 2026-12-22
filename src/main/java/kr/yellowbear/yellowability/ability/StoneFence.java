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

/** 돌담 (F): 잠깐 막는 벽 */
public class StoneFence extends Ability {
    public StoneFence() {
        super("fence", "돌담", Grade.F, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 20, 6,
                "앞에 너비 5칸, 높이 3칸 돌담을 6초 동안 세움", null);
    }

    private static final Material MADE = Material.STONE_BRICKS;
    private final Map<UUID, List<org.bukkit.block.BlockState>> made = new HashMap<>();

    /** 잠깐 놓는 블록. 시간이 지나거나 능력이 없어지면 원래대로 */
    private void put(Player p, Block b, int ticks) {
        var before = b.getState();
        plugin().restore().record(b); // 경기 후 복원 대상
        b.setType(MADE, false);
        made.computeIfAbsent(p.getUniqueId(), k -> new ArrayList<>()).add(before);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            var l = made.get(p.getUniqueId());
            if (l != null && l.remove(before)) undo(before);
        }, ticks);
    }

    private static void undo(org.bukkit.block.BlockState s) { if (s.getBlock().getType() == MADE) s.update(true, false); }

    @Override
    public void forget(UUID u) {
        super.forget(u);
        var l = made.remove(u);
        if (l != null) l.forEach(s -> undo(s));
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        double yaw = Math.toRadians(p.getLocation().getYaw());
        Vector ahead = new Vector(-Math.sin(yaw), 0, Math.cos(yaw)), side = new Vector(Math.cos(yaw), 0, Math.sin(yaw));
        Set<Block> wall = new LinkedHashSet<>();
        for (double k = -2; k <= 2; k += 0.5) for (int y = 0; y < 3; y++)
            wall.add(p.getLocation().add(0, 0.1 + y, 0).add(ahead.clone().multiply(2.2)).add(side.clone().multiply(k)).getBlock());
        wall.removeIf(b -> !b.isEmpty() || !b.getWorld().getNearbyEntities(org.bukkit.util.BoundingBox.of(b), x -> x instanceof LivingEntity).isEmpty());
        if (wall.isEmpty()) return fail(p, "앞에 돌담을 세울 자리가 없어요");
        for (Block b : wall) put(p, b, duration() * 20);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_STONE_PLACE, 1.3f, 0.6f);
        return true;
    }
}
