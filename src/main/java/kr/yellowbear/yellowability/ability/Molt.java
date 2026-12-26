package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.GameListener;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 허물벗기 (B, 1.6.0): 플레이어에게 맞으면 그 피해를 무시하고 뒤로 5칸 순간이동, 있던 자리에 허물 (3초). 30초마다 1번 */
public class Molt extends Ability {
    private final Map<UUID, Long> next = new HashMap<>();

    public Molt() {
        super("molt", "허물벗기", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 30, 0,
                "플레이어에게 맞으면 그 피해를 무시하고 뒤로 5칸 순간이동\n- 있던 자리에 허물이 남음 (3초 뒤 사라짐)\n- 30초마다 1번", SAME);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!(e instanceof EntityDamageByEntityEvent b)) return;
        Player by = GameListener.attacker(b.getDamager());
        if (by == null && b.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player s) by = s;
        if (by == null || by == p) return;
        long now = System.currentTimeMillis();
        if (next.getOrDefault(p.getUniqueId(), 0L) > now) return;
        next.put(p.getUniqueId(), now + 30_000);
        e.setCancelled(true);
        Location was = p.getLocation().clone();
        Vector away = was.toVector().subtract(by.getLocation().toVector()).setY(0);
        if (away.lengthSquared() < 0.01) away = was.getDirection().setY(0).multiply(-1);
        Location to = Fx.free(was.clone().add(away.normalize().multiply(5)));
        to.setYaw(was.getYaw()); to.setPitch(was.getPitch());
        ArmorStand skin = was.getWorld().spawn(was, ArmorStand.class, s -> {
            s.setGravity(false); s.setInvulnerable(true); s.setPersistent(false); s.addScoreboardTag(SHELL);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            if (head.getItemMeta() instanceof SkullMeta m) { m.setOwningPlayer(p); head.setItemMeta(m); }
            s.getEquipment().setHelmet(head);
            s.getEquipment().setChestplate(new ItemStack(Material.LEATHER_CHESTPLATE));
        });
        Bukkit.getScheduler().runTaskLater(plugin(), skin::remove, 60L);
        p.teleport(to);
        was.getWorld().spawnParticle(Particle.CLOUD, was.clone().add(0, 1, 0), 15, 0.3, 0.6, 0.3, 0.02);
        p.getWorld().playSound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.4f);
    }

    @Override
    public void reset(Player p) { next.remove(p.getUniqueId()); }
}
