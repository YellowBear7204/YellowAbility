package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 유령 (S, 1.6.0): 철괴 우클릭 = 4초 동안 블록을 뚫고 지나감 (안 보이고, 공격 불가, 피해 없음). 끝날 때 블록 안이면 가장 가까운 빈 곳으로.
 * 관전 모드를 잠깐 빌려 씀: 탈락으로 세지 않고, 관전자 순간이동·관전자 채팅은 막고, 나가기·재접속·서버 재시작에도 원래 모드로 돌아옴
 */
public class Ghost extends Ability {
    static final int SEC = 4;
    static final Map<UUID, GameMode> PHASE = new HashMap<>();
    static NamespacedKey KEY, HOME_KEY;
    /** 1.6.0 유체 이탈: 돌아올 때 이 자리(몸)로 */
    static final Map<UUID, Location> HOME = new HashMap<>();
    private static boolean listening;

    public Ghost() {
        super("ghost", "유령", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 40, SEC,
                "4초 동안 블록을 뚫고 지나감\n- 그동안 안 보이고, 공격할 수 없고, 피해도 받지 않음\n- 끝날 때 블록 안이면 가장 가까운 빈 곳으로 나옴",
                null);
        Fx.onClear(() -> { for (UUID u : new java.util.HashSet<>(PHASE.keySet())) { Player q = Bukkit.getPlayer(u); if (q != null) solid(q); } });
    }

    public static boolean phasing(Player p) { return PHASE.containsKey(p.getUniqueId()); }

    @Override
    public void onGain(Player p) {
        if (!listening) { listening = true; KEY = new NamespacedKey(plugin(), "ghost_mode"); HOME_KEY = new NamespacedKey(plugin(), "ghost_home"); Bukkit.getPluginManager().registerEvents(new Guard(), plugin()); }
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (phasing(p)) return false;
        PHASE.put(p.getUniqueId(), p.getGameMode());
        p.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, p.getGameMode().name());
        p.getWorld().spawnParticle(Particle.SOUL, p.getLocation().add(0, 1, 0), 25, 0.3, 0.6, 0.3, 0.02);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_VEX_AMBIENT, 1.5f, 0.6f);
        p.setGameMode(GameMode.SPECTATOR);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> solid(p), SEC * 20L); // 능력이 바뀌거나 죽어도 꼭 돌아옴
        return true;
    }

    /** 1.6.0: 유체 이탈처럼 관전 모드를 빌려 쓰는 능력이 시작할 때 (home = 돌아올 자리, 없으면 null) */
    static void phase(Player p, Location home) {
        if (!listening) { listening = true; KEY = new NamespacedKey(plugin0(), "ghost_mode"); HOME_KEY = new NamespacedKey(plugin0(), "ghost_home"); Bukkit.getPluginManager().registerEvents(new Guard(), plugin0()); }
        PHASE.put(p.getUniqueId(), p.getGameMode());
        p.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, p.getGameMode().name());
        if (home != null) {
            HOME.put(p.getUniqueId(), home.clone());
            p.getPersistentDataContainer().set(HOME_KEY, PersistentDataType.STRING, home.getWorld().getName() + ";" + home.getX() + ";" + home.getY() + ";" + home.getZ() + ";" + home.getYaw() + ";" + home.getPitch());
        }
        p.setGameMode(GameMode.SPECTATOR);
    }

    static kr.yellowbear.yellowability.YellowAbility plugin0() { return kr.yellowbear.yellowability.YellowAbility.get(); }

    static void solid(Player p) {
        GameMode g = PHASE.remove(p.getUniqueId());
        if (g == null) return;
        if (KEY != null) p.getPersistentDataContainer().remove(KEY);
        Location home = HOME.remove(p.getUniqueId());
        if (HOME_KEY != null) {
            String h = p.getPersistentDataContainer().get(HOME_KEY, PersistentDataType.STRING);
            p.getPersistentDataContainer().remove(HOME_KEY);
            if (home == null && h != null) try {
                String[] x = h.split(";");
                org.bukkit.World w = Bukkit.getWorld(x[0]);
                if (w != null) home = new Location(w, Double.parseDouble(x[1]), Double.parseDouble(x[2]), Double.parseDouble(x[3]), Float.parseFloat(x[4]), Float.parseFloat(x[5]));
            } catch (RuntimeException ignored) {}
        }
        if (home != null) p.teleport(home);
        if (p.getGameMode() == GameMode.SPECTATOR) p.setGameMode(g == GameMode.SPECTATOR ? GameMode.SURVIVAL : g);
        Location at = p.getLocation();
        if (!at.getBlock().isPassable() || !at.clone().add(0, 1, 0).getBlock().isPassable()) {
            Location to = Fx.free(at);
            to.setYaw(at.getYaw()); to.setPitch(at.getPitch());
            p.teleport(to);
        }
        p.setFallDistance(0);
        p.getWorld().spawnParticle(Particle.SOUL, p.getLocation().add(0, 1, 0), 15, 0.3, 0.6, 0.3, 0.02);
    }

    @Override
    public void reset(Player p) { solid(p); }

    static final class Guard implements Listener {
        @EventHandler(ignoreCancelled = true)
        public void onTp(PlayerTeleportEvent e) { if (e.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE && phasing(e.getPlayer())) e.setCancelled(true); }

        @EventHandler
        public void onQuit(PlayerQuitEvent e) { solid(e.getPlayer()); }

        @EventHandler
        public void onJoin(PlayerJoinEvent e) {
            Player p = e.getPlayer();
            String g = p.getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
            if (g == null) return;
            PHASE.put(p.getUniqueId(), GameMode.valueOf(g));
            solid(p);
        }
    }
}
