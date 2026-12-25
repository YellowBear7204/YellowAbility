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

/** 구름 발판 (C): 높은 곳으로 피하기 */
public class CloudStep extends Ability {
    public CloudStep() {
        super("cloudstep", "구름 발판", Grade.F, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, 8,
                "8칸 위 구름 발판으로 올라감 (8초 동안)\n- 발판 크기: 3×3\n- 발판이 사라지면 나: 느린 낙하 I 4초\n- 머리 위 공간이 비어 있어야 쓸 수 있음", null);
    }

    private static final Material MADE = Material.WHITE_STAINED_GLASS;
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
        Block mid = p.getLocation().getBlock().getRelative(0, 7, 0);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y <= 2; y++)
            if (mid.getY() + y >= p.getWorld().getMaxHeight() || !mid.getRelative(x, y, z).isEmpty()) return fail(p, "머리 위가 비어 있어야 해요");
        for (int y = 2; y < 7; y++) if (!p.getLocation().getBlock().getRelative(0, y, 0).isPassable()) return fail(p, "머리 위가 비어 있어야 해요");
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) put(p, mid.getRelative(x, 0, z), duration() * 20);
        Location to = mid.getLocation().add(0.5, 1, 0.5);
        to.setYaw(p.getLocation().getYaw());
        to.setPitch(p.getLocation().getPitch());
        p.teleport(to);
        p.setFallDistance(0);
        p.getWorld().spawnParticle(Particle.CLOUD, to, 40, 1, 0.2, 1, 0.02);
        p.getWorld().playSound(to, Sound.ENTITY_BREEZE_JUMP, 1f, 1.2f);
        repeat(p, duration() * 20 - 2, 2, i -> { if (i == 1) buff(p, PotionEffectType.SLOW_FALLING, 4, 1); return true; });
        return true;
    }
}
