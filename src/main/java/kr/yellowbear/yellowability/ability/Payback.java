package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.GameListener;
import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

/** 길동무 (C): 나를 죽인 플레이어도 함께 죽음 */
public class Payback extends Ability {
    public Payback() {
        super("payback", "길동무", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "다른 플레이어에게 죽으면 그 처치자도 즉시 함께 죽음 (갑옷·흡수 하트 무시, 처치자 없는 죽음은 발동 안 함, 불사조에게는 안 통함)", SAME);
    }

    private static boolean listening;

    @Override
    public void onSecond(Player p, long sec) {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new Grave(), plugin());
    }

    private final java.util.Set<java.util.UUID> dying = new java.util.HashSet<>();

    final class Grave implements Listener {
        /** 탈락 처리로 능력이 지워지기 전에 길동무인지 기억 */
        @EventHandler(priority = EventPriority.LOWEST)
        public void mark(PlayerDeathEvent e) { if (plugin().abilities().has(e.getEntity(), Payback.this)) dying.add(e.getEntity().getUniqueId()); }

        @EventHandler(priority = EventPriority.MONITOR)
        public void onDeath(PlayerDeathEvent e) {
            Player v = e.getEntity();
            if (!dying.remove(v.getUniqueId()) || !plugin().game().running()) return;
            Player k = GameListener.killer(v);
            if (k == null || k.isDead() || !plugin().game().isAlive(k) || plugin().game().invincible(k)) return;
            Ability phoenix = plugin().abilities().find("phoenix");
            if (phoenix != null && plugin().abilities().has(k, phoenix)) { Msg.send(k, "§6불사조라 길동무의 능력에 당하지 않았어요."); return; }
            Bukkit.getScheduler().runTask(plugin(), () -> {
                if (k.isDead() || !plugin().game().isAlive(k)) return;
                GameListener.credit(k, v); // 킬은 길동무 능력자 것
                k.getWorld().spawnParticle(Particle.SOUL, k.getLocation().add(0, 1, 0), 30, 0.4, 0.8, 0.4, 0.03);
                k.getWorld().playSound(k.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.6f, 1.6f);
                Bukkit.broadcastMessage("§c길동무가 발동 되었습니다. " + v.getName() + "님이 " + k.getName() + "님을 저승길 동무로 선택하였습니다.");
                k.setHealth(0);
            });
        }
    }
}
