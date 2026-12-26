package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

/** 토르 (L, 1.6.0): 철괴 우클릭 = 묠니르가 20칸 날아갔다가 되돌아옴 (갈 때·올 때 지나는 길의 적 모두 피해 7). 패시브: 번개 피해 없음 */
public class Thor extends Ability {
    static final double RANGE = 20, HURT = 7, STEP = 1.2;

    public Thor() {
        super("thor", "토르", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 45, 0,
                "묠니르를 던지면 20칸 날아갔다가 되돌아옴\n- 갈 때 피해 7, 올 때 피해 7 (지나는 길의 적 모두)",
                "번개 피해를 받지 않음");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location at = p.getEyeLocation().subtract(0, 0.3, 0);
        Vector dir = p.getEyeLocation().getDirection().normalize();
        ItemDisplay ham = track(p, p.getWorld().spawn(at, ItemDisplay.class, d -> { d.setItemStack(new ItemStack(Material.MACE)); d.setPersistent(false); d.setTeleportDuration(1); }));
        p.getWorld().playSound(at, Sound.ITEM_TRIDENT_THROW, 1.5f, 0.5f);
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), ham::remove, 130L);
        Set<Entity> out = new HashSet<>(), back = new HashSet<>();
        double[] gone = {0};
        boolean[] returning = {false};
        repeat(p, 1, 120, i -> {
            if (!ham.isValid()) return false;
            Location now = ham.getLocation();
            Vector move;
            if (!returning[0]) {
                Location next = now.clone().add(dir.clone().multiply(STEP));
                if (gone[0] >= RANGE || !next.getBlock().isPassable()) { returning[0] = true; p.getWorld().playSound(now, Sound.ITEM_TRIDENT_RETURN, 1.5f, 0.8f); return true; }
                move = dir.clone().multiply(STEP); gone[0] += STEP;
            } else {
                Vector to = p.getEyeLocation().subtract(0, 0.3, 0).toVector().subtract(now.toVector());
                if (to.length() < 1.5 || now.getWorld() != p.getWorld() || p.isDead()) { ham.remove(); return false; }
                move = to.normalize().multiply(STEP * 1.2);
            }
            Location to = now.clone().add(move);
            ham.teleport(to);
            p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, to, 3, 0.1, 0.1, 0.1, 0);
            Set<Entity> done = returning[0] ? back : out;
            for (Entity e : to.getWorld().getNearbyEntities(to, 1.2, 1.2, 1.2))
                if (e instanceof LivingEntity t && done.add(t) && hostile(p, t)) { hurt(p, t, HURT); t.getWorld().playSound(t.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.6f, 1.5f); }
            if (i == 119) ham.remove();
            return true;
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.LIGHTNING || lightning()) { e.setCancelled(true); p.setFireTicks(0); } }
}
