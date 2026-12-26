package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

/** 오작교 (B, 1.6.0): 철괴 우클릭 = 바라보는 방향으로 다리 (20칸, 폭 2칸, 10초), 빈 칸에만, 끝나면 사라짐 */
public class Ojakgyo extends Ability {
    static final int SEC = 10;

    public Ojakgyo() {
        super("ojakgyo", "오작교", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 30, SEC,
                "바라보는 방향으로 다리를 놓음 (20칸, 폭 2칸, 10초 동안)\n- 빈 칸에만 생기고, 끝나면 사라짐",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Vector d = p.getLocation().getDirection().setY(0);
        if (d.lengthSquared() < 0.01) d = new Vector(0, 0, 1);
        d.normalize();
        Vector side = new Vector(-d.getZ(), 0, d.getX());
        Location base = p.getLocation().clone().add(0, -1, 0);
        TempBlocks.Set set = new TempBlocks.Set();
        for (double s = 1; s <= 20; s += 0.5) for (double w : new double[]{-0.5, 0.5}) {
            Block b = base.clone().add(d.clone().multiply(s)).add(side.clone().multiply(w)).getBlock();
            if (b.getType().isAir() || b.isLiquid()) set.put(b, Material.DARK_OAK_PLANKS.createBlockData());
        }
        if (set.size() == 0) return fail(p, "다리를 놓을 빈 칸이 없어요");
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_WOOD_PLACE, 2f, 0.8f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PARROT_FLY, 1.5f, 1.2f);
        Bukkit.getScheduler().runTaskLater(plugin(), set::restore, SEC * 20L);
        return true;
    }
}
