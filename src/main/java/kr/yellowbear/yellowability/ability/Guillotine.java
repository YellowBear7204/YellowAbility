package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;

/** 단두대 (S, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)의 머리 위에 칼날, 2초 뒤 떨어짐. 그 자리에 그대로 있으면 피해 14, 2칸 넘게 움직이면 피함 */
public class Guillotine extends Ability {
    public Guillotine() {
        super("guillotine", "단두대", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 25, 0,
                "바라보는 적의 머리 위에 칼날을 띄움 (최대 15칸, 2초 뒤 떨어짐)\n- 그 자리에 그대로 있으면 피해 14, 2칸 넘게 움직이면 피함",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 15);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        Location spot = t.getLocation().clone();
        ItemDisplay blade = spot.getWorld().spawn(spot.clone().add(0, t.getHeight() + 2.5, 0), ItemDisplay.class, d -> {
            d.setItemStack(new ItemStack(Material.IRON_AXE));
            d.setPersistent(false);
            d.setTeleportDuration(2);
        });
        spot.getWorld().playSound(spot, Sound.BLOCK_CHAIN_HIT, 1.5f, 0.6f);
        int[] n = {0};
        org.bukkit.scheduler.BukkitTask[] task = new org.bukkit.scheduler.BukkitTask[1];
        task[0] = Bukkit.getScheduler().runTaskTimer(plugin(), () -> {
            int i = n[0]++;
            if (!blade.isValid()) { task[0].cancel(); return; }
            if (i < 40) {
                for (int k = 0; k < 12; k++) { double a = Math.PI * 2 * k / 12; spot.getWorld().spawnParticle(Particle.DUST, spot.getX() + Math.cos(a) * 2, spot.getY() + 0.1, spot.getZ() + Math.sin(a) * 2, 1, 0, 0, 0, 0, new Particle.DustOptions(org.bukkit.Color.RED, 1f)); }
                return;
            }
            Location now = blade.getLocation().add(0, -0.8, 0);
            blade.teleport(now);
            if (now.getY() > spot.getY() + 1) return;
            task[0].cancel();
            blade.remove();
            spot.getWorld().playSound(spot, Sound.ITEM_TRIDENT_HIT_GROUND, 1.5f, 0.6f);
            if (t.isValid() && !t.isDead() && t.getWorld() == spot.getWorld() && t.getLocation().distanceSquared(spot) <= 4 && p.isOnline()) hurt(p, t, 14);
        }, 0L, 1L);
        return true;
    }
}
