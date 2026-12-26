package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.*;

/** 옥황상제 (GOD, 1.6.0): 철괴 우클릭 = 8초 동안 모든 적에게 싸움 금지. 어기고 플레이어를 때린 적(화살 포함): 벼락 피해 7 (1초에 1번). 나는 자유 */
public class JadeEmperor extends Ability {
    static final int SEC = 8;
    record Ban(UUID by, long until) {}
    static final Map<UUID, Ban> BAN = new HashMap<>(); // 적 → 금지한 사람
    static final Map<UUID, Long> STRUCK = new HashMap<>();
    private static boolean listening;

    public JadeEmperor() {
        super("jadeemperor", "옥황상제", Grade.GOD, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 100, SEC,
                "8초 동안 모든 적에게 싸움을 금지함 (거리 상관없음)\n- 어기고 플레이어를 때린 적: 벼락 피해 7 (1초에 1번)\n- 화살로 맞혀도 어긴 것으로 침\n- 나는 자유롭게 싸울 수 있음\n- 전체 알림: \"(닉네임)님이 싸움을 금지했습니다.\"",
                "번개 피해를 받지 않음");
    }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Fx.onClear(() -> { BAN.clear(); STRUCK.clear(); });
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
            public void onHit(EntityDamageByEntityEvent e) {
                if (BAN.isEmpty() || !(e.getEntity() instanceof Player) || Installment.paying()) return; // 1.6.3: 할부로 나중에 들어온 피해는 새 타격이 아님
                Entity d = e.getDamager();
                if (d instanceof Projectile pr && pr.getShooter() instanceof Entity s) d = s;
                if (!(d instanceof Player q) || q == e.getEntity()) return;
                Ban b = BAN.get(q.getUniqueId());
                long now = System.currentTimeMillis();
                if (b == null || b.until() < now) return;
                if (now - STRUCK.getOrDefault(q.getUniqueId(), 0L) < 1000) return;
                Player by = Bukkit.getPlayer(b.by());
                if (by == null) return;
                STRUCK.put(q.getUniqueId(), now);
                Bukkit.getScheduler().runTask(plugin(), () -> {
                    if (!q.isValid() || q.isDead()) return;
                    q.getWorld().strikeLightningEffect(q.getLocation());
                    hurtLightning(by, q, 7);
                });
            }
        }, plugin());
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        long until = System.currentTimeMillis() + SEC * 1000L;
        for (Player q : enemyPlayers(p)) BAN.put(q.getUniqueId(), new Ban(p.getUniqueId(), until));
        Msg.all("§6" + p.getName() + "님이 싸움을 금지했습니다.");
        for (Player q : Bukkit.getOnlinePlayers()) q.playSound(q.getLocation(), org.bukkit.Sound.BLOCK_BELL_USE, 1f, 0.6f);
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.LIGHTNING || lightning()) { e.setCancelled(true); p.setFireTicks(0); } }

    @Override
    public void reset(Player p) { BAN.values().removeIf(b -> b.by().equals(p.getUniqueId())); }
}
