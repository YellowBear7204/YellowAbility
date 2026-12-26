package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerVelocityEvent;

import java.util.*;

/**
 * 무궁화 꽃이 (SS, 1.6.0): 철괴 우클릭 = 3초를 센 뒤 20칸 안에서 움직이는 적을 벌함. 세는 동안 적 화면에 남은 시간.
 * 다 센 뒤 1.5초 안에 움직인 적: 피해 11. 시선은 돌려도 되고, 밀려서 움직인 것은 세지 않음
 */
public class RedLight extends Ability {
    static final Map<UUID, Long> PUSHED = new HashMap<>();
    private static boolean listening;

    public RedLight() {
        super("redlight", "무궁화 꽃이", Grade.SS, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 45, 0,
                "3초를 센 뒤 20칸 안에서 움직이는 적 플레이어를 벌함\n- 세는 동안 적의 화면에 남은 시간이 보임\n- 다 센 뒤 1.5초 안에 움직인 적: 피해 11\n- 가만히 있으면 피해 없음 (시선은 돌려도 됨)\n- 밀리거나 피해를 받은 뒤 0.9초 안에 움직인 것은 세지 않음",
                null);
    }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
            public void onPush(PlayerVelocityEvent e) { prune(); PUSHED.put(e.getPlayer().getUniqueId(), System.currentTimeMillis()); }
            @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
            public void onHurt(EntityDamageEvent e) { if (e.getEntity() instanceof Player q) { prune(); } if (e.getEntity() instanceof Player q) PUSHED.put(q.getUniqueId(), System.currentTimeMillis()); }
        }, plugin());
    }

    /** 1.6.1: 오래된 기록은 지움 (계속 쌓이지 않게) */
    static void prune() { if (PUSHED.size() > 32) { long old = System.currentTimeMillis() - 5000; PUSHED.values().removeIf(t -> t < old); } }
    static boolean pushed(Player q) { return System.currentTimeMillis() - PUSHED.getOrDefault(q.getUniqueId(), 0L) < 900; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        String[] words = {"무궁화", "꽃이", "피었습니다!"};
        Map<UUID, Location> still = new HashMap<>();
        Set<UUID> punished = new HashSet<>();
        repeat(p, 1, 90, i -> {
            List<Player> near = new ArrayList<>();
            for (LivingEntity t : enemies(p, 20)) if (t instanceof Player q) near.add(q);
            if (i < 60) {
                if (i % 20 == 0) {
                    for (Player q : near) { q.sendTitle("§c" + words[i / 20], "§f" + (3 - i / 20) + "초 뒤 움직이면 안 돼요", 0, 22, 4); q.playSound(q.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 0.8f + i / 60f); }
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 0.8f + i / 60f);
                }
                return true;
            }
            if (i == 60) for (Player q : near) { still.put(q.getUniqueId(), q.getLocation().clone()); q.sendTitle("§4멈춰!", "", 0, 30, 5); q.playSound(q.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.6f, 1.4f); }
            for (Player q : near) {
                Location s = still.get(q.getUniqueId()), now = q.getLocation();
                if (s == null || punished.contains(q.getUniqueId())) continue;
                if (pushed(q)) { still.put(q.getUniqueId(), now.clone()); continue; } // 밀린 것은 세지 않고 기준점만 옮김
                if (s.getWorld() == now.getWorld() && s.distanceSquared(now) > 0.04) {
                    punished.add(q.getUniqueId());
                    if (hurt(p, q, 11)) q.getWorld().playSound(q.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 1.6f);
                }
            }
            return true;
        });
        return true;
    }
}
