package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** 되받아치기 (C, 1.6.0): 방패로 공격을 막은 뒤 1초 안의 근접 타격 피해 +3. 방패 1 지급 */
public class Riposte extends Ability {
    private final Map<UUID, Long> parried = new HashMap<>();

    public Riposte() {
        super("riposte", "되받아치기", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "방패로 공격을 막은 뒤 1초 안의 근접 타격 피해 +3", SAME);
    }

    @Override
    public List<ItemStack> giveItems() { return new ArrayList<>(List.of(new ItemStack(Material.SHIELD))); }

    @SuppressWarnings("deprecation")
    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!(e instanceof EntityDamageByEntityEvent) || !p.isBlocking()) return;
        if (e.isApplicable(EntityDamageEvent.DamageModifier.BLOCKING) && e.getDamage(EntityDamageEvent.DamageModifier.BLOCKING) < 0)
            parried.put(p.getUniqueId(), System.currentTimeMillis());
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        Long t = parried.remove(p.getUniqueId());
        if (t == null || System.currentTimeMillis() - t > 1000) return;
        e.setDamage(e.getDamage() + 3);
        e.getEntity().getWorld().spawnParticle(Particle.CRIT, e.getEntity().getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.2);
    }

    @Override
    public void reset(Player p) { parried.remove(p.getUniqueId()); }
}
