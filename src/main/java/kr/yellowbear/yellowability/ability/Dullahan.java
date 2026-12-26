package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.SkeletonHorse;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 듈라한 (S, 1.6.0): 철괴 우클릭 = 해골 말을 불러 올라탐 (15초). 탄 동안 근접 피해 +3. 내리면 말은 사라짐 */
public class Dullahan extends Ability {
    static final int SEC = 15;
    static final Map<UUID, UUID> HORSE = new HashMap<>();
    private static boolean listening;

    public Dullahan() {
        super("dullahan", "듈라한", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 40, SEC,
                "해골 말을 불러 올라탐 (15초 동안)\n- 탄 동안 근접 피해 +3\n- 말에서 내리면 말은 사라짐",
                null);
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Ride(), plugin()); } }

    static SkeletonHorse horse(Player p) {
        UUID h = HORSE.get(p.getUniqueId());
        return h != null && Bukkit.getEntity(h) instanceof SkeletonHorse s && s.isValid() ? s : null;
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (p.isInsideVehicle()) p.leaveVehicle();
        SkeletonHorse h = p.getWorld().spawn(p.getLocation(), SkeletonHorse.class, s -> {
            s.setTamed(true); s.setOwner(p); s.setAdult(); s.setPersistent(false);
            s.getInventory().setSaddle(new ItemStack(org.bukkit.Material.SADDLE));
            s.setInvulnerable(true);
            s.addScoreboardTag("ya_dullahan");
        });
        track(p, h);
        h.addPassenger(p);
        HORSE.put(p.getUniqueId(), h.getUniqueId());
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_SKELETON_HORSE_AMBIENT, 1.5f, 0.8f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (h.isValid()) h.remove(); HORSE.remove(p.getUniqueId(), h.getUniqueId()); }, SEC * 20L);
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { SkeletonHorse h = horse(p); if (h != null && p.getVehicle() == h) e.setDamage(e.getDamage() + 3); }

    @Override
    public void reset(Player p) { SkeletonHorse h = horse(p); if (h != null) h.remove(); HORSE.remove(p.getUniqueId()); }

    static final class Ride implements Listener {
        @EventHandler
        public void onDismount(EntityDismountEvent e) {
            if (!(e.getEntity() instanceof Player p) || !e.getDismounted().getScoreboardTags().contains("ya_dullahan")) return;
            e.getDismounted().remove();
            HORSE.remove(p.getUniqueId());
        }
    }
}
