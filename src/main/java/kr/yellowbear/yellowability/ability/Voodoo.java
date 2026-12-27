package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.*;

/** 부두술사 (SS, 1.6.0): 철괴 우클릭 = 바라보는 적(20칸)의 저주 인형을 내 앞에 (8초). 인형을 때리면 그 피해의 50%를 적이 받음 (벽·거리 상관없음, 나만 때릴 수 있음). 적이 40칸 밖이면 끝 */
public class Voodoo extends Ability {
    static final int SEC = 8;
    record Doll(UUID owner, UUID victim) {}
    static final Map<UUID, Doll> DOLL = new HashMap<>();
    private static boolean listening;
    private static final java.util.Map<java.util.UUID, Long> LAST = new java.util.HashMap<>();

    public Voodoo() {
        super("voodoo", "부두술사", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 50, SEC,
                "바라보는 적 플레이어의 저주 인형을 내 앞에 만듦 (최대 20칸, 8초 동안)\n- 인형을 때리면 그 피해의 50%를 적이 받음\n- 벽이 있거나 멀리 있어도 통함\n- 인형은 나만 때릴 수 있음 (0.5초에 1번)\n- 적이 40칸 밖으로 벗어나면 끝남",
                null);
    }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.HIGH)
            public void onHit(EntityDamageEvent e) {
                Doll d = DOLL.get(e.getEntity().getUniqueId());
                if (d == null) return;
                e.setCancelled(true);
                if (!(e instanceof EntityDamageByEntityEvent by)) return;
                Entity src = by.getDamager();
                if (src instanceof Projectile pr && pr.getShooter() instanceof Entity s) src = s;
                if (!(src instanceof Player q) || !q.getUniqueId().equals(d.owner())) return;
                Player v = Bukkit.getPlayer(d.victim());
                if (v == null || v.isDead()) return;
                long now = System.currentTimeMillis(); // 1.6.5: 인형은 0.5초에 1번만 전달 (공격 딜레이 없는 설정에서 연타하면 초당 30 넘게 들어가던 것)
                if (now - LAST.getOrDefault(v.getUniqueId(), 0L) < 500) return;
                LAST.put(v.getUniqueId(), now);
                double dmg = by.getDamage() * 0.5;
                Bukkit.getScheduler().runTask(plugin(), () -> { if (hurt(q, v, dmg)) v.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, v.getLocation().add(0, 1, 0), 4, 0.3, 0.4, 0.3, 0.1); });
                e.getEntity().getWorld().playSound(e.getEntity().getLocation(), Sound.ENTITY_ARMOR_STAND_HIT, 1f, 0.6f);
            }
        }, plugin());
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 20);
        if (!(t instanceof Player q)) return fail(p, "바라보는 적 플레이어가 없어요");
        Location at = p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(1.6));
        at.setYaw(p.getLocation().getYaw() + 180);
        ArmorStand doll = track(p, at.getWorld().spawn(Fx.free(at), ArmorStand.class, a -> {
            a.setSmall(true);
            a.setArms(true);
            a.setBasePlate(false);
            a.setPersistent(false);
            a.addScoreboardTag(SHELL);
            a.setCustomName("§5" + q.getName() + "의 인형");
            a.setCustomNameVisible(true);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            if (head.getItemMeta() instanceof SkullMeta m) { m.setOwningPlayer(q); head.setItemMeta(m); }
            a.getEquipment().setHelmet(head);
            a.getEquipment().setChestplate(new ItemStack(Material.LEATHER_CHESTPLATE));
        }));
        DOLL.put(doll.getUniqueId(), new Doll(p.getUniqueId(), q.getUniqueId()));
        p.getWorld().playSound(at, Sound.ENTITY_WITCH_CELEBRATE, 1.2f, 0.8f);
        repeat(p, 10, SEC * 2 + 1, i -> {
            if (i >= SEC * 2 || !doll.isValid() || !q.isOnline() || q.isDead() || q.getWorld() != doll.getWorld() || q.getLocation().distanceSquared(doll.getLocation()) > 1600) { end(doll); return false; }
            doll.getWorld().spawnParticle(Particle.WITCH, doll.getLocation().add(0, 0.8, 0), 3, 0.2, 0.3, 0.2, 0);
            return true;
        });
        Bukkit.getScheduler().runTaskLater(plugin(), () -> end(doll), SEC * 20L + 2);
        return true;
    }

    static void end(ArmorStand doll) { DOLL.remove(doll.getUniqueId()); doll.remove(); }

    @Override
    public void reset(Player p) { DOLL.values().removeIf(d -> d.owner().equals(p.getUniqueId())); }
}
