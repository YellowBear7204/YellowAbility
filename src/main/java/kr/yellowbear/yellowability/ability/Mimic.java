package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 미믹 (A, 1.6.0): 철괴 우클릭 = 상자로 변해 숨음 (최대 20초, 움직이면 풀림). 3칸 안에 적이 오면 깨묾: 피해 8 + 2초 이동 불가. 상자일 때 맞으면 피해 2배 */
public class Mimic extends Ability {
    static final int SEC = 20;
    record Box(BlockDisplay look, ArmorStand body, Location at) {}
    static final Map<UUID, Box> BOX = new HashMap<>();
    static final Map<UUID, UUID> BODY = new HashMap<>();
    private static boolean listening;

    public Mimic() {
        super("mimic", "미믹", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 30, SEC,
                "상자로 변해 숨음 (최대 20초, 움직이면 풀림)\n- 3칸 안에 적이 오면 깨묾: 피해 8 + 2초 이동 불가\n- 상자일 때 맞으면 피해 2배",
                null);
        Fx.onClear(() -> { for (UUID u : new java.util.HashSet<>(BOX.keySet())) { Player q = Bukkit.getPlayer(u); if (q != null) open(q); } });
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Hit(), plugin()); } }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (BOX.containsKey(p.getUniqueId())) return false;
        Location at = p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
        at.setYaw(p.getLocation().getYaw());
        BlockDisplay look = at.getWorld().spawn(at, BlockDisplay.class, b -> {
            b.setBlock(Material.CHEST.createBlockData());
            b.setTransformation(new Transformation(new Vector3f(-0.5f, 0, -0.5f), new AxisAngle4f(), new Vector3f(1, 1, 1), new AxisAngle4f()));
            b.setPersistent(false);
        });
        ArmorStand body = at.getWorld().spawn(at, ArmorStand.class, s -> {
            s.setInvisible(true); s.setGravity(false); s.setSmall(false); s.setBasePlate(false); s.setPersistent(false); s.setSilent(true);
            s.addScoreboardTag(SHELL);
        });
        track(p, look); track(p, body);
        BOX.put(p.getUniqueId(), new Box(look, body, p.getLocation().clone()));
        BODY.put(body.getUniqueId(), p.getUniqueId());
        for (Player v : Bukkit.getOnlinePlayers()) if (v != p && v.getGameMode() != org.bukkit.GameMode.SPECTATOR) v.hidePlayer(plugin(), p);
        activate(p, SEC);
        p.getWorld().playSound(at, Sound.BLOCK_CHEST_CLOSE, 1f, 0.8f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> open(p), SEC * 20L + 2);
        repeat(p, 2, SEC * 10, i -> {
            Box b = BOX.get(p.getUniqueId());
            if (b == null) return false;
            if (p.getLocation().getWorld() != b.at().getWorld() || p.getLocation().distanceSquared(b.at()) > 0.04) { open(p); return false; }
            for (LivingEntity t : enemies(p, 3)) {
                if (t == b.body()) continue;
                open(p);
                p.getWorld().playSound(p.getLocation(), Sound.BLOCK_CHEST_OPEN, 1.5f, 0.6f);
                if (hurt(p, t, 8)) Fx.root(t, 2);
                return false;
            }
            return true;
        });
        return true;
    }

    static void open(Player p) {
        Box b = BOX.remove(p.getUniqueId());
        if (b == null) return;
        BODY.remove(b.body().getUniqueId());
        b.look().remove(); b.body().remove();
        for (Player v : Bukkit.getOnlinePlayers()) if (v != p) v.showPlayer(kr.yellowbear.yellowability.YellowAbility.get(), p);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (BOX.containsKey(p.getUniqueId())) e.setDamage(e.getDamage() * 2); }

    @Override
    public void reset(Player p) { open(p); deactivate(p); }

    static final class Hit implements Listener {
        @EventHandler(priority = EventPriority.LOWEST)
        public void onHit(EntityDamageEvent e) {
            UUID owner = BODY.get(e.getEntity().getUniqueId());
            if (owner == null) return;
            e.setCancelled(true);
            Player p = Bukkit.getPlayer(owner);
            if (p == null || !(e instanceof EntityDamageByEntityEvent b)) return;
            Player by = kr.yellowbear.yellowability.GameListener.attacker(b.getDamager());
            if (by == null || by == p) return;
            p.setNoDamageTicks(0);
            p.damage(b.getDamage(), by);
        }

        @EventHandler
        public void onTouch(PlayerArmorStandManipulateEvent e) { if (BODY.containsKey(e.getRightClicked().getUniqueId())) e.setCancelled(true); }
    }
}
