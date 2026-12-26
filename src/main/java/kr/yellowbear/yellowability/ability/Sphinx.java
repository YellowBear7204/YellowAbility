package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 스핑크스 (L, 1.6.0): 철괴 우클릭 = 바라보는 적(20칸)에게 덧셈·뺄셈 문제. 8초 안에 채팅으로 못 맞히면 피해 14 (방어구 무시), 맞히면 내가 피해 4.
 * 문제를 받은 사람이 채팅에 적은 숫자는 다른 사람에게 보이지 않음
 */
public class Sphinx extends Ability {
    static final int RANGE = 20, SEC = 8;
    static final double HURT = 14, BACK = 4;
    record Riddle(UUID by, int answer, long id) {}
    static final Map<UUID, Riddle> ASKED = new ConcurrentHashMap<>();
    private static boolean listening;

    public Sphinx() {
        super("sphinx", "스핑크스", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 55, 0,
                "바라보는 적에게 수수께끼를 냄 (최대 20칸)\n- 채팅에 덧셈·뺄셈 문제가 뜸 (예: 17 + 8 = ?)\n- 8초 안에 채팅으로 못 맞히면 피해 14 (방어구 무시)\n- 맞히면 내가 피해 4",
                null);
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Answer(), plugin()); Fx.onClear(ASKED::clear); } }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, RANGE);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        if (ASKED.containsKey(t.getUniqueId())) return fail(p, "이미 수수께끼를 풀고 있는 적이에요");
        var r = ThreadLocalRandom.current();
        int a = r.nextInt(10, 50), b = r.nextInt(2, 30);
        boolean plus = r.nextBoolean();
        if (!plus && b > a) { int x = a; a = b; b = x; }
        int ans = plus ? a + b : a - b;
        long id = System.nanoTime();
        Riddle rd = new Riddle(p.getUniqueId(), ans, id);
        ASKED.put(t.getUniqueId(), rd);
        String q = a + (plus ? " + " : " - ") + b + " = ?";
        if (t instanceof Player tp) {
            Msg.send(tp, "§6스핑크스의 수수께끼: §e" + q + " §7(" + SEC + "초 안에 채팅으로 답하세요)");
            tp.sendTitle("§6" + q, "§7채팅으로 답하세요 (" + SEC + "초)", 0, 40, 10);
            tp.playSound(tp.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 0.6f);
        }
        Msg.bar(p, "§6" + t.getName() + "에게 문제를 냈어요: " + q);
        repeat(p, 20, SEC + 1, i -> { // 1.6.3: 내가 죽거나 능력을 잃으면 문제도 사라짐 (예전엔 게임 끝까지 상대 채팅 숫자가 막혔음)
            Riddle now = ASKED.get(t.getUniqueId());
            if (now == null || now.id() != id) return false;
            if (t instanceof Player tp && i < SEC) Msg.bar(tp, "§6" + q + " §7(" + (SEC - i) + "초)");
            if (i < SEC) return true;
            ASKED.remove(t.getUniqueId());
            if (t.isValid() && !t.isDead()) {
                if (t instanceof Player tp) Msg.send(tp, "§c시간 안에 못 맞혔어요. 답은 " + ans);
                t.getWorld().playSound(t.getLocation(), Sound.ENTITY_EVOKER_PREPARE_ATTACK, 1f, 0.6f);
                hurtPierce(p, t, HURT);
            }
            return false;
        }, () -> ASKED.remove(t.getUniqueId(), rd));
        return true;
    }

    final class Answer implements Listener {
        @EventHandler(priority = EventPriority.LOWEST)
        public void onChat(AsyncPlayerChatEvent e) {
            Riddle r = ASKED.get(e.getPlayer().getUniqueId());
            if (r == null) return;
            String m = e.getMessage().trim();
            if (!m.matches("-?\\d{1,5}")) return;
            e.setCancelled(true); // 답은 다른 사람에게 안 보임
            int v = Integer.parseInt(m);
            Player t = e.getPlayer();
            Bukkit.getScheduler().runTask(plugin(), () -> {
                Riddle now = ASKED.get(t.getUniqueId());
                if (now == null || now.id() != r.id()) return;
                if (v != now.answer()) { Msg.send(t, "§c틀렸어요. 다시 답해 보세요."); return; }
                ASKED.remove(t.getUniqueId());
                Msg.send(t, "§a정답이에요!");
                t.playSound(t.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.4f);
                Player by = Bukkit.getPlayer(now.by());
                if (by != null && by.isValid() && !by.isDead()) {
                    Msg.bar(by, "§c" + t.getName() + "님이 수수께끼를 맞혔어요");
                    by.setNoDamageTicks(0);
                    by.damage(BACK);
                }
            });
        }
    }
}
