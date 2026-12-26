package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

/** 물귀신 (B, 1.6.0): 철괴 우클릭 = 바라보는 적(12칸)의 발밑 3×3칸을 3초 동안 물웅덩이로, 대상은 2초 동안 아래로 끌려감. 패시브: 물속에서 숨 쉴 수 있음 */
public class Mulgwisin extends Ability {
    public Mulgwisin() {
        super("mulgwisin", "물귀신", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 25, 0,
                "바라보는 적의 발밑을 물웅덩이로 바꾸고 끌어내림 (최대 12칸)\n- 3×3칸 물이 3초 동안 생김, 대상은 2초 동안 아래로 끌려감",
                "물속에서 숨 쉴 수 있음");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 12);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        Block feet = t.getLocation().getBlock();
        TempBlocks.Set set = new TempBlocks.Set();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy >= -2; dy--) {
            Block b = feet.getRelative(dx, dy, dz);
            if (b.getType().isAir() || b.getType().isSolid() && dy < 0) set.put(b, Material.WATER.createBlockData());
        }
        Location c = feet.getLocation().add(0.5, 0, 0.5);
        c.getWorld().playSound(c, Sound.ENTITY_DROWNED_AMBIENT_WATER, 1.5f, 0.6f);
        repeat(p, 2, 20, i -> { if (t.isValid()) t.setVelocity(new Vector(t.getVelocity().getX() * 0.5, -0.35, t.getVelocity().getZ() * 0.5)); return true; });
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { set.restore(); Fx.unstick(c, 3); }, 60L);
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.DROWNING) { e.setCancelled(true); p.setRemainingAir(p.getMaximumAir()); } }
}
