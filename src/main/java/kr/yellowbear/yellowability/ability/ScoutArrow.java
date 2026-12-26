package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/** 탐지 화살 (A, 1.6.0): 철괴 우클릭 후 활 쏘기 = 다음 화살이 박힌 곳 12칸 안의 적에게 발광 6초 */
public class ScoutArrow extends Ability {
    private final Set<UUID> armed = new HashSet<>();
    static final Map<UUID, UUID> SCOUT = new HashMap<>();
    private static boolean listening;

    public ScoutArrow() {
        super("scoutarrow", "탐지 화살", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 25, 0,
                "다음 화살이 탐지 화살이 됨\n- 화살이 박힌 곳 12칸 안의 적: 발광 6초",
                null);
    }

    @Override
    public String usage() { return "철괴 우클릭 후 활 쏘기"; }

    @Override
    public List<ItemStack> giveItems() { return new ArrayList<>(List.of(new ItemStack(Material.BOW), new ItemStack(Material.ARROW, 64))); }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Land(), plugin()); } }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        armed.add(p.getUniqueId());
        kr.yellowbear.yellowability.Msg.bar(p, "§e다음 화살이 탐지 화살이 돼요");
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.4f);
        return true;
    }

    @Override
    public void onShoot(Player p, EntityShootBowEvent e) {
        if (armed.remove(p.getUniqueId()) && e.getProjectile() instanceof AbstractArrow a) SCOUT.put(a.getUniqueId(), p.getUniqueId());
    }

    @Override
    public void reset(Player p) { armed.remove(p.getUniqueId()); }

    final class Land implements Listener {
        @EventHandler
        public void onHit(ProjectileHitEvent e) {
            UUID by = SCOUT.remove(e.getEntity().getUniqueId());
            if (by == null || !(Bukkit.getPlayer(by) instanceof Player p)) return;
            Location c = e.getEntity().getLocation();
            c.getWorld().spawnParticle(Particle.FLASH, c, 1);
            c.getWorld().playSound(c, Sound.BLOCK_BELL_USE, 1.5f, 1.6f);
            for (LivingEntity t : enemies(p, c, 12)) effect(t, PotionEffectType.GLOWING, 6, 1);
        }
    }
}
