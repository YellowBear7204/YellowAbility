package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/** 태엽 인형 (A, 1.6.0): 웅크려 1초마다 1단계 (최대 4). 일어서면 5초 동안 단계마다 근접 피해 +1, 3단계부터 신속 II. 끝난 뒤 8초 동안 다시 못 감음 (쿨타임은 끝난 뒤부터) */
public class Clockwork extends Ability {
    static final int SEC = 5;
    private final Map<UUID, Integer> wound = new HashMap<>(), stage = new HashMap<>();
    private final Map<UUID, Long> until = new HashMap<>(), next = new HashMap<>();

    public Clockwork() {
        super("clockwork", "태엽 인형", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 8, SEC,
                "웅크려 태엽을 감은 만큼 잠깐 강해짐\n- 1초 웅크릴 때마다 1단계 (최대 4단계)\n- 일어서면 5초 동안 단계마다 근접 피해 +1\n- 3단계부터 신속 II\n- 끝난 뒤 8초 동안은 다시 감을 수 없음", SAME);
        Fx.onClear(() -> { wound.clear(); stage.clear(); until.clear(); next.clear(); });
    }

    @Override
    public String usage() { return "웅크리기 (자동)"; }

    @Override
    public void onGain(Player p) {
        tick(2, q -> {
            UUID u = q.getUniqueId();
            long now = System.currentTimeMillis();
            Long end = until.get(u);
            if (end != null) {
                if (end > now) { if (stage.getOrDefault(u, 0) >= 3) buff(q, PotionEffectType.SPEED, 0.3, 2); return; }
                until.remove(u); stage.remove(u);
                next.put(u, now + cooldown * 1000L);
                plugin().abilities().restartCooldown(q); // 쿨타임 표시 (끝난 뒤부터 8초)
                q.playSound(q.getLocation(), Sound.BLOCK_CHAIN_PLACE, 1f, 0.6f);
                return;
            }
            if (next.getOrDefault(u, 0L) > now || !plugin().game().canUseAbility(q)) { wound.remove(u); return; }
            if (q.isSneaking()) {
                int w = wound.merge(u, 1, Integer::sum); // 2틱마다 1 → 10 = 1초
                if (w % 10 == 0 && w / 10 <= 4) { q.playSound(q.getLocation(), Sound.BLOCK_LEVER_CLICK, 1f, 0.8f + w / 40f); Msg.bar(q, "§6태엽 " + (w / 10) + "단계"); }
                return;
            }
            Integer w = wound.remove(u);
            int s = w == null ? 0 : Math.min(4, w / 10);
            if (s <= 0) return;
            stage.put(u, s);
            until.put(u, now + SEC * 1000L);
            q.playSound(q.getLocation(), Sound.BLOCK_PISTON_EXTEND, 1f, 1.6f);
            Msg.bar(q, "§6태엽 " + s + "단계 풀림! §7(5초 동안 근접 피해 +" + s + (s >= 3 ? ", 신속 II" : "") + ")");
        });
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        Long end = until.get(p.getUniqueId());
        if (end != null && end > System.currentTimeMillis()) e.setDamage(e.getDamage() + stage.getOrDefault(p.getUniqueId(), 0));
    }

    @Override
    public void reset(Player p) { UUID u = p.getUniqueId(); wound.remove(u); stage.remove(u); until.remove(u); next.remove(u); }
}
