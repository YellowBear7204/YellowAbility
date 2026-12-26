package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** 울르 (S, 1.6.0): 철괴 우클릭 후 활 쏘기 = 다음 화살이 서리 화살, 맞은 적 이동 불가 (날아간 거리 10칸마다 1초, 최대 3.5초) + 피해 +3 */
public class Ullr extends Ability {
    private final Set<UUID> armed = new HashSet<>();
    private final Map<UUID, Location> frost = new HashMap<>();

    public Ullr() {
        super("ullr", "울르", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 40, 0,
                "다음 화살이 서리 화살이 됨\n- 맞은 적: 이동 불가 (날아간 거리 10칸 1초, 20칸 2초, 30칸 3초, 40칸부터 3.5초)\n- 10칸보다 가까우면 이동 불가 없음\n- 피해 +3",
                null);
    }

    @Override
    public String usage() { return "철괴 우클릭 후 활 쏘기"; }

    @Override
    public List<ItemStack> giveItems() { return new ArrayList<>(List.of(new ItemStack(Material.BOW), new ItemStack(Material.ARROW, 64))); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        armed.add(p.getUniqueId());
        p.playSound(p.getLocation(), Sound.BLOCK_POWDER_SNOW_PLACE, 1f, 1.2f);
        kr.yellowbear.yellowability.Msg.bar(p, "§b다음 화살이 서리 화살이 돼요");
        return true;
    }

    @Override
    public void onShoot(Player p, EntityShootBowEvent e) {
        if (!armed.remove(p.getUniqueId()) || !(e.getProjectile() instanceof AbstractArrow a)) return;
        frost.put(a.getUniqueId(), p.getLocation().clone());
        repeat(p, 1, 100, i -> { if (!a.isValid() || a.isInBlock()) { if (!a.isValid() || a.isInBlock()) frost.remove(a.getUniqueId()); return false; } a.getWorld().spawnParticle(Particle.SNOWFLAKE, a.getLocation(), 2, 0, 0, 0, 0); return true; });
    }

    @Override
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) {
        Location from = frost.remove(proj.getUniqueId());
        if (from == null || !(e.getEntity() instanceof LivingEntity t)) return;
        e.setDamage(e.getDamage() + 3);
        double d = from.getWorld() == t.getWorld() ? from.distance(t.getLocation()) : 0;
        double sec = Math.min(3.5, Math.floor(d / 10));
        if (sec > 0) Fx.root(t, sec);
        t.getWorld().spawnParticle(Particle.SNOWFLAKE, t.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.02);
        t.getWorld().playSound(t.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 1.4f);
    }

    @Override
    public void reset(Player p) { armed.remove(p.getUniqueId()); }
}
