package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Material;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** 주몽 (S, 1.6.0): 화살을 연달아 맞힐수록 화살 피해 +1.5씩 (최대 +6), 한 발이라도 빗나가면 처음부터. 활 1, 화살 64 */
public class Jumong extends Ability {
    private final Map<UUID, Integer> streak = new HashMap<>();

    public Jumong() {
        super("jumong", "주몽", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "적 플레이어를 화살로 연달아 맞힐수록 화살 피해가 늘어남\n- 맞힐 때마다 +1.5 (최대 +6)\n- 한 발이라도 빗나가면 처음부터", SAME);
        Fx.onClear(streak::clear);
    }

    @Override
    public List<ItemStack> giveItems() { return new ArrayList<>(List.of(new ItemStack(Material.BOW), new ItemStack(Material.ARROW, 64))); }

    private boolean listening;

    /** 1.6.0: 그냥 쏜 화살은 기술 화살 표시(ya_skill)가 없어 onLand 가 안 불려서, 빗나감을 직접 봄 */
    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        org.bukkit.Bukkit.getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.MONITOR)
            public void onHit(ProjectileHitEvent e) {
                if (e.getEntity().hasMetadata("ya_skill") || !(e.getEntity().getShooter() instanceof Player q) || !plugin().abilities().has(q, Jumong.this)) return;
                onLand(q, e.getEntity(), e);
            }
        }, plugin());
    }

    @Override
    public void onLand(Player p, Projectile proj, ProjectileHitEvent e) {
        if (!(proj instanceof AbstractArrow) || e.getHitEntity() != null) return;
        if (streak.remove(p.getUniqueId()) != null) Msg.bar(p, "§7빗나갔어요. 연속 명중이 처음부터예요");
    }

    @Override
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) {
        if (!(proj instanceof AbstractArrow) || !(e.getEntity() instanceof Player)) return;
        int n = streak.getOrDefault(p.getUniqueId(), 0);
        e.setDamage(e.getDamage() + Math.min(6, 1.5 * n));
        streak.put(p.getUniqueId(), n + 1);
        Msg.bar(p, "§6연속 명중 " + (n + 1) + " §7(다음 화살 +" + Math.min(6, 1.5 * (n + 1)) + ")");
    }

    @Override
    public void reset(Player p) { streak.remove(p.getUniqueId()); }
}
