package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.*;

/** 켄타우로스 (C, 1.6.0): 활을 당기는 동안에도 느려지지 않음 (당기는 동안 이동 속도 ×5로 맞춤), 달리면서(움직이며) 쏜 화살 피해 +1. 활 1, 화살 64 */
public class Centaur extends Ability {
    static final String KEY = "centaur_draw", RUN = "ya_centaur_run";
    private final Set<UUID> drawing = new HashSet<>();
    private final Map<UUID, org.bukkit.Location> last = new HashMap<>();
    private final Map<UUID, Double> pace = new HashMap<>();

    public Centaur() {
        super("centaur", "켄타우로스", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "활을 당기는 동안에도 느려지지 않음\n- 달리면서 쏜 화살 피해 +1", SAME);
    }

    @Override
    public List<ItemStack> giveItems() { return new ArrayList<>(List.of(new ItemStack(Material.BOW), new ItemStack(Material.ARROW, 64))); }

    static boolean bow(ItemStack i) { return i != null && (i.getType() == Material.BOW || i.getType() == Material.CROSSBOW); }

    @Override
    public void onGain(Player p) {
        tick(1, q -> {
            boolean d = q.isHandRaised() && (bow(q.getInventory().getItemInMainHand()) || bow(q.getInventory().getItemInOffHand())) && plugin().game().canUseAbility(q);
            if (d && drawing.add(q.getUniqueId())) Attrs.add(q, Attribute.GENERIC_MOVEMENT_SPEED, KEY, 4, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
            else if (!d && drawing.remove(q.getUniqueId())) Attrs.remove(q, Attribute.GENERIC_MOVEMENT_SPEED, KEY);
            org.bukkit.Location l = q.getLocation(), o = last.put(q.getUniqueId(), l);
            if (o != null && o.getWorld() == l.getWorld()) pace.put(q.getUniqueId(), Math.hypot(l.getX() - o.getX(), l.getZ() - o.getZ()));
        });
    }

    @Override
    public void onShoot(Player p, EntityShootBowEvent e) {
        if (p.isSprinting() || pace.getOrDefault(p.getUniqueId(), 0.0) > 0.1) e.getProjectile().setMetadata(RUN, new FixedMetadataValue(plugin(), true));
    }

    @Override
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) {
        if (proj instanceof AbstractArrow && proj.hasMetadata(RUN)) e.setDamage(e.getDamage() + 1);
    }

    @Override
    public void reset(Player p) { drawing.remove(p.getUniqueId()); last.remove(p.getUniqueId()); pace.remove(p.getUniqueId()); Attrs.remove(p, Attribute.GENERIC_MOVEMENT_SPEED, KEY); }
}
