package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * 예지 (GOD, 1.6.0): 철괴 우클릭 = 6초 동안 근접·화살·능력 피해를 모두 피함, 때린 적의 등 뒤로 순간이동 (1초에 1번, 15칸 안, 설 자리가 없으면 피하기만).
 * 공허·/kill 은 못 피함. 패시브: 10칸 안의 적이 나를 겨누면 소리로 알려 줌
 */
public class Foresight extends Ability {
    static final int SEC = 6;
    private final Map<UUID, Long> blink = new HashMap<>(), warned = new HashMap<>();

    public Foresight() {
        super("foresight", "예지", Grade.GOD, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 100, SEC,
                "6초 동안 나에게 오는 공격을 미리 보고 모두 피함\n- 근접·화살·능력 피해를 받지 않음\n- 때린 적의 등 뒤로 순간이동 (1초에 1번, 15칸 안)\n- 설 자리가 없으면 피하기만 함\n- 공허·/kill·자기장·낙하·불·용암·익사·질식 같은 주변 피해는 피하지 못함",
                "10칸 안의 적이 나를 겨누면 소리로 알려 줌");
    }

    @Override
    public void onGain(Player p) {
        tick(5, q -> {
            if (!plugin().game().canUseAbility(q)) return;
            long now = System.currentTimeMillis();
            if (now - warned.getOrDefault(q.getUniqueId(), 0L) < 2000) return;
            for (Player e : enemyPlayers(q)) {
                if (e.getWorld() != q.getWorld() || e.getLocation().distanceSquared(q.getLocation()) > 100) continue;
                ItemStack h = e.getInventory().getItemInMainHand();
                boolean aiming = e.isHandRaised() && (h.getType() == Material.BOW || h.getType() == Material.CROSSBOW || h.getType() == Material.TRIDENT) || looksAt(e, q.getLocation().add(0, 1, 0), 8);
                if (!aiming || !looksAt(e, q.getLocation().add(0, 1, 0), 15)) continue;
                warned.put(q.getUniqueId(), now);
                q.playSound(q.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 1.8f);
                break;
            }
        });
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.5f, 1.4f);
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!active(p)) return;
        switch (e.getCause()) {
            case VOID, KILL, SUICIDE, WORLD_BORDER, STARVATION, FALL, FIRE, FIRE_TICK, LAVA, DROWNING, SUFFOCATION, HOT_FLOOR, CRAMMING, FREEZE -> { return; }
            default -> {}
        }
        if (!(e instanceof EntityDamageByEntityEvent) && e.getCause() != EntityDamageEvent.DamageCause.MAGIC && e.getCause() != EntityDamageEvent.DamageCause.LIGHTNING
                && e.getCause() != EntityDamageEvent.DamageCause.POISON && e.getCause() != EntityDamageEvent.DamageCause.WITHER) return;
        e.setCancelled(true);
        p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 6, 0.3, 0.5, 0.3, 0.02);
        if (!(e instanceof EntityDamageByEntityEvent d)) return;
        Entity by = d.getDamager();
        if (by instanceof Projectile pr && pr.getShooter() instanceof Entity s) { pr.remove(); by = s; }
        if (!(by instanceof LivingEntity l) || l == p || l.getWorld() != p.getWorld() || l.getLocation().distanceSquared(p.getLocation()) > 225) return;
        long now = System.currentTimeMillis();
        if (now - blink.getOrDefault(p.getUniqueId(), 0L) < 1000) return;
        Vector back = l.getLocation().getDirection().setY(0);
        if (back.lengthSquared() < 0.01) return;
        Location to = l.getLocation().clone().subtract(back.normalize().multiply(1.3));
        if (!to.getBlock().isPassable() || !to.clone().add(0, 1, 0).getBlock().isPassable() || to.clone().add(0, -0.2, 0).getBlock().isPassable() && to.clone().add(0, -1.2, 0).getBlock().isPassable()) return;
        blink.put(p.getUniqueId(), now);
        to.setDirection(l.getLocation().toVector().subtract(to.toVector()));
        org.bukkit.Bukkit.getScheduler().runTask(plugin(), () -> { if (p.isValid()) { p.teleport(to); p.setFallDistance(0); p.getWorld().playSound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.6f); } });
    }

    @Override
    public void reset(Player p) { blink.remove(p.getUniqueId()); warned.remove(p.getUniqueId()); deactivate(p); }
}
