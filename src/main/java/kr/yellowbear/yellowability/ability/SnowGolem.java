package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Snowman;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.EntityBlockFormEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 눈 골렘 (B, 1.4.0): 철괴 우클릭 = 내 자리에 눈 골렘 3마리 (10초 뒤 사라짐, 주변 적에게 눈덩이를 던짐).
 * 이 능력자가 던진 눈덩이와 골렘의 눈덩이는 적에게 피해 1. 골렘은 바닥에 눈을 남기고(경기 후 복원), 더위·비에 녹지 않음
 */
public class SnowGolem extends Ability {
    static final int COUNT = 3, SEC = 10, SNOWBALLS = 128, STACK = 64;
    static final double HIT = 1, RANGE = 12;
    static final String TAG = "ya_snowgolem";
    private static boolean listening;

    public SnowGolem() {
        super("snowgolem", "눈 골렘", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 50, SEC,
                "철괴 우클릭 시 자신의 위치에 눈 골렘 3마리를 소환.\n- 적에게 눈덩이를 맞출 시 피해 1.", null);
    }

    @Override
    public String usage() { return "철괴 우클릭, 눈덩이"; }

    /** 눈덩이 128개 (64개 두 묶음) */
    @Override
    public List<ItemStack> giveItems() {
        ItemStack it = new ItemStack(Material.SNOWBALL, SNOWBALLS);
        var m = it.getItemMeta();
        m.setMaxStackSize(STACK); // 보통 눈덩이는 16개씩이라 64개씩 쌓이게
        it.setItemMeta(m);
        return new ArrayList<>(List.of(it));
    }

    @Override
    public String passiveLine() { return "(눈덩이 128, 64개 묶음 2개)"; }

    @Override
    public void onGain(Player p) { listen(); }

    private void listen() { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Guard(), plugin()); } }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        listen();
        List<Snowman> golems = new ArrayList<>();
        for (int k = 0; k < COUNT; k++) {
            double a = Math.PI * 2 * k / COUNT;
            golems.add(track(p, p.getWorld().spawn(p.getLocation().add(Math.cos(a) * 1.5, 0, Math.sin(a) * 1.5), Snowman.class, g -> {
                g.setPersistent(false);
                g.setDerp(false);
                g.addScoreboardTag(TAG);
                g.setCustomName("§f" + p.getName() + "의 눈 골렘");
            })));
        }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_SNOW_GOLEM_AMBIENT, 1.2f, 1f);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_SNOW_PLACE, 1.2f, 0.8f);
        repeat(p, 10, SEC * 2 + 1, i -> {
            if (i == SEC * 2) { golems.forEach(Entity::remove); return false; }
            for (Snowman g : golems) {
                if (!g.isValid()) continue;
                LivingEntity best = null;
                double near = RANGE + 1;
                for (LivingEntity t : enemies(p, g.getLocation(), RANGE)) {
                    if (t instanceof Snowman s && s.getScoreboardTags().contains(TAG)) continue;
                    double d = t.getLocation().distance(g.getLocation());
                    if (d < near) { near = d; best = t; }
                }
                g.setTarget(best); // 주인·아군은 노리지 않게 계속 다시 정함
            }
            return true;
        });
        // 1.4.0: 보통 눈 골렘처럼 지나간 바닥에 눈. 평원처럼 따뜻한 곳에서도 남게 직접 깔고, 경기가 끝나면 복원
        repeat(p, 2, SEC * 10, i -> {
            for (Snowman g : golems) if (g.isValid()) snow(g.getLocation().getBlock());
            return true;
        });
        return true;
    }

    private void snow(org.bukkit.block.Block b) {
        if (!b.getType().isAir() || !b.getRelative(org.bukkit.block.BlockFace.DOWN).getType().isOccluding()) return;
        plugin().restore().record(b);
        b.setType(Material.SNOW);
    }

    /** 눈덩이를 던진 주인 (능력자 자신이거나 그의 눈 골렘). 아니면 null */
    private Player owner(Snowball s) {
        if (s.getShooter() instanceof Player p) return plugin().abilities().has(p, this) ? p : null;
        if (s.getShooter() instanceof Snowman g && g.getScoreboardTags().contains(TAG) && g.hasMetadata("ya_owner")) {
            Player p = Bukkit.getPlayer(UUID.fromString(g.getMetadata("ya_owner").get(0).asString()));
            return p != null && plugin().abilities().has(p, this) ? p : null;
        }
        return null;
    }

    final class Guard implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onHit(EntityDamageByEntityEvent e) {
            if (!(e.getDamager() instanceof Snowball s)) return;
            Player p = owner(s);
            if (p == null) return;
            if (!hostile(p, e.getEntity())) { if (s.getShooter() instanceof Snowman) e.setCancelled(true); return; } // 골렘 눈덩이는 주인·아군에게 안 맞음
            e.setDamage(HIT);
        }

        /** 1.4.0: 보통 눈 골렘처럼 바닥에 눈을 남김. 남은 눈은 경기가 끝나면 경기장 복원으로 사라짐 */
        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onSnow(EntityBlockFormEvent e) { if (e.getEntity().getScoreboardTags().contains(TAG)) plugin().restore().record(e.getBlock()); }

        /** 더위·비·물에 녹지 않음 */
        @EventHandler(ignoreCancelled = true)
        public void onMelt(EntityDamageEvent e) {
            if (!e.getEntity().getScoreboardTags().contains(TAG)) return;
            var c = e.getCause();
            if (c == EntityDamageEvent.DamageCause.MELTING || c == EntityDamageEvent.DamageCause.DROWNING || c == EntityDamageEvent.DamageCause.FIRE_TICK) e.setCancelled(true);
        }
    }
}
