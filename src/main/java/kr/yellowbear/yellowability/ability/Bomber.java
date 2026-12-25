package kr.yellowbear.yellowability.ability;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;

/** 폭탄마 (S): 우클릭 TNT 던지기 + 1.3.7 타격 시 머리 위 TNT (10초 뒤 폭발, 때리면 넘어감). 두 기술은 쿨타임 공유 */
public class Bomber extends Ability {
    public Bomber() {
        super("bomber", "폭탄마", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "철괴 우클릭: 불붙은 TNT를 던짐 (2초 뒤 폭발)\n철괴 타격: 맞은 적 머리에 TNT를 붙임 (10초)\n- 3초 남으면 전체 채팅에 3, 2, 1 카운트\n- 붙은 사람이 다른 플레이어를 때리면 넘어감\n- 폭탄마에게도 넘길 수 있음\n- 넘겨받고 0.5초 동안은 다시 못 넘김\n- 붙은 사람이 죽거나 나가면 터지지 않고 사라짐\n- 두 기술은 쿨타임을 함께 씀\n- 부서진 블록은 경기 후 복원",
                "폭발 피해 70% 감소");
    }

    static final int FUSE = 200;           // 10초
    static final long PASS_GAP = 500;      // 넘긴 직후 0.5초 동안 다시 못 넘김

    /** 머리 위 TNT 하나 */
    static final class Bomb {
        final Player bomber; LivingEntity carrier; BlockDisplay look; int left = FUSE; long passedAt; BukkitTask task;
        Bomb(Player bomber, LivingEntity carrier) { this.bomber = bomber; this.carrier = carrier; }
    }
    static final Map<UUID, Bomb> bombs = new HashMap<>(); // 붙은 사람 → TNT
    private static boolean listening;

    @Override
    public boolean triggers(Trigger how) { return how == Trigger.RIGHT_CLICK || how == Trigger.HIT; }

    @Override
    public String usage() { return "철괴 우클릭 / 철괴 타격"; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (hit != null && target != null) return attach(p, target);
        TNTPrimed t = track(p, p.getWorld().spawn(p.getEyeLocation(), TNTPrimed.class));
        t.setSource(p);
        t.setFuseTicks(40);
        t.setVelocity(p.getEyeLocation().getDirection().multiply(0.9).add(new Vector(0, 0.2, 0)));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_TNT_PRIMED, 1f, 1f);
        return true;
    }

    private boolean attach(Player p, LivingEntity t) {
        if (bombs.containsKey(t.getUniqueId())) return fail(p, "이미 TNT가 붙어 있어요");
        if (!listening) { Bukkit.getPluginManager().registerEvents(new Pass(), plugin()); listening = true; }
        Bomb b = new Bomb(p, t);
        bombs.put(t.getUniqueId(), b);
        mount(b, t);
        t.getWorld().playSound(t.getLocation(), Sound.ENTITY_TNT_PRIMED, 1f, 1f);
        b.task = Bukkit.getScheduler().runTaskTimer(plugin(), () -> tick(b), 1L, 1L);
        return true;
    }

    /** 머리 위에 TNT 블록 모양을 태움 */
    private static void mount(Bomb b, LivingEntity t) {
        if (b.look != null) b.look.remove();
        BlockDisplay d = t.getWorld().spawn(t.getLocation().add(0, t.getHeight(), 0), BlockDisplay.class, x -> {
            x.setBlock(Material.TNT.createBlockData());
            x.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(-0.35f, 0.05f, -0.35f), new org.joml.Quaternionf(), new org.joml.Vector3f(0.7f, 0.7f, 0.7f), new org.joml.Quaternionf()));
            x.setPersistent(false);
        });
        t.addPassenger(d);
        b.look = d;
    }

    private static void tick(Bomb b) {
        LivingEntity c = b.carrier;
        boolean gone = !c.isValid() || c.isDead() || (c instanceof Player cp && (!cp.isOnline() || cp.getGameMode() == GameMode.SPECTATOR)) || !b.bomber.isOnline();
        if (gone) { remove(b); return; } // 죽거나 나가거나 관전자가 되면 터지지 않고 사라짐
        if (b.look == null || !b.look.isValid() || !c.getPassengers().contains(b.look)) mount(b, c);
        b.left--;
        Location head = c.getLocation().add(0, c.getHeight() + 0.5, 0);
        if (b.left % 4 == 0) c.getWorld().spawnParticle(Particle.SMOKE, head.clone().add(0, 0.4, 0), 2, 0.05, 0.05, 0.05, 0.01);
        if (b.left % 20 == 0 && b.left > 0) {
            c.getWorld().playSound(head, Sound.ENTITY_TNT_PRIMED, 0.6f, 1.4f);
            if (b.left <= 60) Bukkit.broadcastMessage("§c[폭탄마] §f" + c.getName() + "님 머리 위 TNT 폭발까지 §c" + (b.left / 20) + "§f초!"); // 1.0.1: 3초 남으면 전체 카운트
            if (c instanceof Player cp) cp.spigot().sendMessage(net.md_5.bungee.api.ChatMessageType.ACTION_BAR, new net.md_5.bungee.api.chat.TextComponent("§c머리 위 TNT 폭발까지 " + (b.left / 20) + "초! 다른 플레이어를 때려 넘기세요"));
        }
        if (b.left > 0) return;
        remove(b);
        TNTPrimed boom = c.getWorld().spawn(head, TNTPrimed.class);
        boom.setSource(b.bomber);
        boom.setFuseTicks(0);
    }

    private static void remove(Bomb b) {
        if (b.task != null) b.task.cancel();
        if (b.look != null) b.look.remove();
        bombs.remove(b.carrier.getUniqueId(), b);
    }

    /** 이 폭탄마가 붙인 TNT를 모두 없앰 (능력 회수·경기 끝) */
    @Override
    public void reset(Player p) {
        for (Bomb b : new ArrayList<>(bombs.values())) if (b.bomber.getUniqueId().equals(p.getUniqueId())) remove(b);
    }

    /** TNT가 붙은 사람이 다른 플레이어를 직접 때리면 넘어감 (타이머는 이어서) */
    static final class Pass implements Listener {
        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onHit(EntityDamageByEntityEvent e) {
            if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK || Ability.dealing()) return;
            if (!(e.getDamager() instanceof Player from) || !(e.getEntity() instanceof Player to) || from == to) return;
            Bomb b = bombs.get(from.getUniqueId());
            if (b == null || bombs.containsKey(to.getUniqueId()) || to.getGameMode() == GameMode.SPECTATOR) return;
            long now = System.currentTimeMillis();
            if (now - b.passedAt < PASS_GAP) return;
            bombs.remove(from.getUniqueId());
            b.carrier = to; b.passedAt = now;
            bombs.put(to.getUniqueId(), b);
            mount(b, to);
            to.getWorld().playSound(to.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1f, 0.6f);
            from.spigot().sendMessage(net.md_5.bungee.api.ChatMessageType.ACTION_BAR, new net.md_5.bungee.api.chat.TextComponent("§aTNT를 " + to.getName() + "에게 넘겼어요"));
        }
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        var c = e.getCause();
        if (c == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION || c == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION)
            e.setDamage(e.getDamage() * 0.3);
    }
}
