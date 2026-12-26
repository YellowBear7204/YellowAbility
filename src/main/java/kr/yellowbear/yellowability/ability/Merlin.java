package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.GameListener;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Sheep;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 멀린 (L, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)을 4초 동안 양으로 바꿈. 대상: 공격·능력 사용 불가, 움직일 수만 있음, 피해는 그대로.
 * 플레이어는 다른 사람 화면에서 숨기고 그 자리를 따라다니는 양을 보여 줌 (양이 맞으면 안의 플레이어가 대신 맞음). 몹은 그 자리에 양만 보이고 몸은 투명
 */
public class Merlin extends Ability {
    static final int RANGE = 15, SEC = 4;
    /** 양 → 안의 대상 */
    static final Map<UUID, UUID> SHEEP = new HashMap<>();
    private static boolean listening;

    public Merlin() {
        super("merlin", "멀린", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 55, SEC,
                "바라보는 적을 양으로 바꿈 (최대 " + RANGE + "칸, 4초 동안)\n- 대상: 공격·능력 사용 불가, 움직일 수만 있음\n- 양일 때도 피해는 그대로 받음",
                null);
    }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new Wool(), plugin());
        Fx.onClear(() -> { for (Map.Entry<UUID, UUID> en : new java.util.ArrayList<>(SHEEP.entrySet())) { if (Bukkit.getEntity(en.getKey()) instanceof Entity e) e.remove(); if (Bukkit.getEntity(en.getValue()) instanceof LivingEntity t) hide(t, false); } SHEEP.clear(); });
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, RANGE);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        if (SHEEP.containsValue(t.getUniqueId())) return fail(p, "이미 양이 된 적이에요");
        double sec = SEC * Fx.factor(t, "polymorph");
        if (sec <= 0) { fail(p, "변하지 않는 적이에요"); return true; }
        Fx.disarm(t, sec);
        Fx.seal(t, sec);
        Sheep s = track(p, t.getWorld().spawn(t.getLocation(), Sheep.class, x -> {
            x.setPersistent(false); x.setAware(false); x.setCollidable(false); x.setSilent(true);
            x.addScoreboardTag(SHELL); x.setCustomName(t.getName()); x.setCustomNameVisible(true);
        }));
        SHEEP.put(s.getUniqueId(), t.getUniqueId());
        hide(t, true);
        t.getWorld().spawnParticle(Particle.POOF, t.getLocation().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.02);
        p.getWorld().playSound(t.getLocation(), Sound.ENTITY_SHEEP_AMBIENT, 1.5f, 1f);
        long end = (long) (sec * 20);
        Runnable undo = () -> { SHEEP.remove(s.getUniqueId()); s.remove(); if (t.isValid()) { hide(t, false); t.getWorld().spawnParticle(Particle.POOF, t.getLocation().add(0, 1, 0), 15, 0.3, 0.6, 0.3, 0.02); } };
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (SHEEP.containsKey(s.getUniqueId())) undo.run(); }, end + 2); // 내가 먼저 죽어도 풀림
        repeat(p, 1, (int) end + 1, i -> {
            if (!SHEEP.containsKey(s.getUniqueId())) return false;
            if (i >= end || !t.isValid() || t.isDead() || !s.isValid()) { undo.run(); return false; }
            Location l = t.getLocation();
            if (s.getWorld() != l.getWorld() || s.getLocation().distanceSquared(l) > 0.0025) s.teleport(l);
            return true;
        });
        return true;
    }

    private void hide(LivingEntity t, boolean hide) {
        if (t instanceof Player q) { for (Player v : Bukkit.getOnlinePlayers()) if (v != q) { if (hide) v.hidePlayer(plugin(), q); else v.showPlayer(plugin(), q); } }
        else t.setInvisible(hide);
    }

    final class Wool implements Listener {
        /** 양이 맞으면 안의 대상이 대신 맞음 */
        @EventHandler(priority = EventPriority.LOWEST)
        public void onHit(EntityDamageEvent e) {
            UUID in = SHEEP.get(e.getEntity().getUniqueId());
            if (in == null) return;
            e.setCancelled(true);
            if (!(Bukkit.getEntity(in) instanceof LivingEntity t) || t.isDead()) return;
            if (e instanceof EntityDamageByEntityEvent b) {
                Entity d = b.getDamager();
                Player by = GameListener.attacker(d);
                if (by == null && d instanceof Projectile pr && pr.getShooter() instanceof Player sp) by = sp;
                if (by == null || by == t || !harmable(by, t)) return;
                if (d instanceof Projectile pr) pr.remove();
                skillHurt(by, t, b.getDamage(), false);
                t.setVelocity(t.getVelocity().add(t.getLocation().toVector().subtract(d.getLocation().toVector()).setY(0).normalize().multiply(0.4).setY(0.3)));
            }
        }

        @EventHandler
        public void onJoin(org.bukkit.event.player.PlayerJoinEvent e) { for (UUID u : SHEEP.values()) if (Bukkit.getPlayer(u) instanceof Player q) e.getPlayer().hidePlayer(plugin(), q); }
    }
}
