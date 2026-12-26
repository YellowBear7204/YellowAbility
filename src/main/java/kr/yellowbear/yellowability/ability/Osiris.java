package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 오시리스 (SS, 1.6.0): 철괴 우클릭 = 서 있는 곳에 관 (60초). 그 사이 죽으면 관에서 체력 10으로 되살아남. 적이 5번 때리면 관이 부서짐 */
public class Osiris extends Ability {
    static final int SEC = 60, HITS = 5;
    static final String TAG = "ya_coffin";
    record Coffin(UUID stand, UUID owner, int[] hits) {}
    static final Map<UUID, Coffin> BY_OWNER = new HashMap<>();
    private static boolean listening;

    public Osiris() {
        super("osiris", "오시리스", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 120, SEC,
                "서 있는 곳에 관을 놓음 (60초 동안)\n- 그 사이 죽으면 관에서 체력 10으로 되살아남\n- 관은 적이 부술 수 있음 (5번 때리면 부서짐)",
                null);
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Lid(), plugin()); Fx.onClear(BY_OWNER::clear); } }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        remove(p);
        Location at = p.getLocation().clone();
        ArmorStand s = track(p, at.getWorld().spawn(at, ArmorStand.class, a -> {
            a.setPersistent(false); a.setGravity(false); a.setBasePlate(false); a.setArms(false);
            a.addScoreboardTag(TAG); a.setCustomName("§6" + p.getName() + "의 관"); a.setCustomNameVisible(true);
            var eq = a.getEquipment(); if (eq != null) eq.setHelmet(new ItemStack(Material.DARK_OAK_LOG));
            a.setInvisible(true);
        }));
        Coffin c = new Coffin(s.getUniqueId(), p.getUniqueId(), new int[]{0});
        BY_OWNER.put(p.getUniqueId(), c);
        p.getWorld().playSound(at, Sound.BLOCK_WOOD_PLACE, 1.5f, 0.6f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (BY_OWNER.get(p.getUniqueId()) == c) remove(p); }, SEC * 20L);
        return true;
    }

    static void remove(Player p) {
        Coffin c = BY_OWNER.remove(p.getUniqueId());
        if (c != null && Bukkit.getEntity(c.stand()) instanceof ArmorStand s) s.remove();
    }

    @Override
    public void onFatal(Player p, EntityDamageEvent e) {
        if (e.isCancelled()) return;
        Coffin c = BY_OWNER.get(p.getUniqueId());
        if (c == null || !(Bukkit.getEntity(c.stand()) instanceof ArmorStand s) || !s.isValid()) return;
        e.setCancelled(true);
        Location to = Fx.free(s.getLocation());
        to.setYaw(p.getLocation().getYaw());
        remove(p);
        p.setFireTicks(0); p.setFallDistance(0); p.setNoDamageTicks(20);
        p.teleport(to);
        p.setHealth(Math.min(maxHealth(p), 10));
        p.getWorld().playSound(to, Sound.ITEM_TOTEM_USE, 1f, 0.7f);
        p.getWorld().spawnParticle(Particle.SOUL, to.clone().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.03);
        Msg.send(p, "§6관에서 되살아났어요!");
    }

    @Override
    public void reset(Player p) { remove(p); }

    static final class Lid implements Listener {
        @EventHandler(priority = EventPriority.LOWEST)
        public void onHit(EntityDamageEvent e) {
            if (!e.getEntity().getScoreboardTags().contains(TAG)) return;
            e.setCancelled(true);
            if (!(e instanceof EntityDamageByEntityEvent b)) return;
            Player by = kr.yellowbear.yellowability.GameListener.attacker(b.getDamager());
            if (by == null && b.getDamager() instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof Player sp) by = sp;
            for (Coffin c : BY_OWNER.values()) {
                if (!c.stand().equals(e.getEntity().getUniqueId())) continue;
                Player owner = Bukkit.getPlayer(c.owner());
                if (by == null || owner == null || !harmable(by, owner)) return;
                c.hits()[0]++;
                e.getEntity().getWorld().playSound(e.getEntity().getLocation(), Sound.BLOCK_WOOD_HIT, 1.5f, 0.8f);
                if (c.hits()[0] >= HITS) { e.getEntity().getWorld().playSound(e.getEntity().getLocation(), Sound.BLOCK_WOOD_BREAK, 1.5f, 0.6f); remove(owner); Msg.bar(owner, "§c관이 부서졌어요"); }
                return;
            }
        }

        /** 관(갑옷 거치대)을 건드려 장비를 가져가지 못하게 */
        @EventHandler(ignoreCancelled = true)
        public void onTouch(org.bukkit.event.player.PlayerArmorStandManipulateEvent e) { if (e.getRightClicked().getScoreboardTags().contains(TAG)) e.setCancelled(true); }
    }
}
