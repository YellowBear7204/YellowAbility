package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

/** 자석 (A, 1.6.0): 철괴 우클릭 = 5초 동안 금속 갑옷을 입은 8칸 안의 적이 끌려오고, 나에게 날아오는 화살이 비껴감 */
public class Magnet extends Ability {
    static final int SEC = 5;

    public Magnet() {
        super("magnet", "자석", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 30, SEC,
                "5초 동안 자석이 됨\n- 철·사슬·금·다이아몬드·네더라이트 갑옷을 입은 8칸 안의 적이 끌려옴\n- 나에게 날아오는 화살이 비껴감",
                null);
    }

    static boolean metal(LivingEntity t) {
        if (t.getEquipment() == null) return false;
        for (ItemStack it : t.getEquipment().getArmorContents()) {
            if (it == null) continue;
            String n = it.getType().name();
            if (n.startsWith("IRON_") || n.startsWith("CHAINMAIL_") || n.startsWith("GOLDEN_") || n.startsWith("DIAMOND_") || n.startsWith("NETHERITE_")) return true;
        }
        return false;
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_AMBIENT, 1.5f, 1.8f);
        repeat(p, 2, SEC * 10, i -> {
            p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 1, 0), 3, 0.5, 0.6, 0.5, 0);
            for (LivingEntity t : enemies(p, 8)) {
                if (!metal(t)) continue;
                Vector d = p.getLocation().toVector().subtract(t.getLocation().toVector());
                if (d.lengthSquared() < 2.5) continue;
                shove(p, t, d.normalize().multiply(0.35).setY(Math.max(0.05, t.getVelocity().getY())));
            }
            return active(p);
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!active(p) || !(e instanceof EntityDamageByEntityEvent b) || !(b.getDamager() instanceof AbstractArrow a)) return;
        e.setCancelled(true);
        a.setVelocity(a.getVelocity().multiply(-0.2).add(new Vector(0, 0.3, 0)));
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.5f, 2f);
    }

    @Override
    public void reset(Player p) { deactivate(p); }
}
