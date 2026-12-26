package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** 수리검 (B, 1.6.0): 철괴 우클릭 = 수리검 3개를 연달아 던짐 (최대 12칸), 1개당 피해 2 */
public class Shuriken extends Ability {
    static final Set<UUID> STAR = new HashSet<>();

    public Shuriken() {
        super("shuriken", "수리검", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 12, 0,
                "수리검 3개를 연달아 던짐 (최대 12칸)\n- 1개당 피해 2",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        repeat(p, 4, 3, i -> {
            Snowball s = p.launchProjectile(Snowball.class, p.getEyeLocation().getDirection().multiply(2.2));
            s.setItem(new ItemStack(Material.NETHER_STAR));
            STAR.add(s.getUniqueId());
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITCH_THROW, 1f, 1.8f);
            Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (s.isValid()) s.remove(); STAR.remove(s.getUniqueId()); }, 6L); // 2.2칸 × 6틱 ≈ 12칸
            return true;
        });
        return true;
    }

    private boolean listening;

    /** 1.6.0: 눈덩이 피해(0)는 방금 맞은 무적 시간에 막혀 2·3번째가 안 들어가서, 맞는 순간 직접 피해 2를 줌 */
    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.HIGH)
            public void onHit(org.bukkit.event.entity.ProjectileHitEvent e) {
                Projectile pr = e.getEntity();
                if (!STAR.contains(pr.getUniqueId()) || !(pr.getShooter() instanceof Player q) || !(e.getHitEntity() instanceof LivingEntity t)) return;
                STAR.remove(pr.getUniqueId());
                e.setCancelled(true); pr.remove();
                if (!plugin().abilities().has(q, Shuriken.this) || !hostile(q, t)) return;
                t.setNoDamageTicks(0);
                hurt(q, t, 2);
            }
        }, plugin());
    }

    @Override
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) {
        if (!STAR.remove(proj.getUniqueId())) return;
        if (e.getEntity() instanceof LivingEntity t) t.setNoDamageTicks(0);
        e.setDamage(2);
    }
}
