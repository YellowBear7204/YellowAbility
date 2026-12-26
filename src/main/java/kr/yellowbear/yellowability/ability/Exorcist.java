package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.*;

/** 퇴마사 (B, 1.6.0): 철괴 우클릭 = 12칸 안에서 적이 불러낸 것(늑대·망자·분신·소환된 몬스터)을 모두 없앰, 1마리마다 주인에게 피해 2 (최대 8). 없으면 못 씀. 패시브: 불러낸 몬스터에게 받는 피해 50% 감소 */
public class Exorcist extends Ability {
    public Exorcist() {
        super("exorcist", "퇴마사", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 25, 0,
                "12칸 안에서 적이 불러낸 것을 모두 없앰\n- 늑대·망자·분신·소환된 몬스터가 대상\n- 1마리마다 주인에게 피해 2 (최대 8)\n- 없앨 것이 없으면 쓸 수 없음 (쿨타임 안 돎)",
                "불러낸 몬스터에게 받는 피해 50% 감소");
    }

    /** 불러낸 것의 주인 (없으면 null) */
    static UUID ownerOf(Entity e) {
        Minions.Own o = Minions.OWNER.get(e.getUniqueId());
        if (o != null) return o.owner();
        if (e instanceof Tameable t && t.isTamed() && t.getOwner() != null) return t.getOwner().getUniqueId();
        return null;
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Map<UUID, Integer> count = new HashMap<>();
        List<Entity> gone = new ArrayList<>();
        for (Entity e : p.getNearbyEntities(12, 12, 12)) {
            if (!(e instanceof LivingEntity) || e instanceof Player || e.getLocation().distanceSquared(p.getLocation()) > 144) continue;
            UUID o = ownerOf(e);
            if (o == null || o.equals(p.getUniqueId())) continue;
            Player owner = Bukkit.getPlayer(o);
            if (owner != null && !hostile(p, owner)) continue;
            gone.add(e);
            count.merge(o, 1, Integer::sum);
        }
        if (gone.isEmpty()) return fail(p, "12칸 안에 적이 불러낸 것이 없어요");
        for (Entity e : gone) { e.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, e.getLocation().add(0, 0.8, 0), 15, 0.3, 0.5, 0.3, 0.02); Minions.OWNER.remove(e.getUniqueId()); e.remove(); }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_EVOKER_PREPARE_WOLOLO, 1.5f, 1f);
        count.forEach((o, n) -> { Player owner = Bukkit.getPlayer(o); if (owner != null && !owner.isDead()) hurt(p, owner, Math.min(8, 2 * n)); });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e instanceof EntityDamageByEntityEvent d && !(d.getDamager() instanceof Player)) {
            Entity src = d.getDamager();
            if (src instanceof Projectile pr && pr.getShooter() instanceof Entity s) src = s;
            if (!(src instanceof Player) && ownerOf(src) != null) e.setDamage(e.getDamage() * 0.5);
        }
    }
}
