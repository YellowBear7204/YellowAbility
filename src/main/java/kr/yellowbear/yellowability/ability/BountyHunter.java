package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 현상금 사냥꾼 (SS, 1.6.0): 무작위 적 1명이 현상범. 현상범은 나에게만 보이는 표시 + 방향·거리 표시.
 * 현상범을 처치하면 최대 체력 +4, 근접 피해 +1 (최대 3번). 처치하거나 현상범이 죽으면 새로 정해짐
 */
public class BountyHunter extends Ability {
    static final String KEY = "bounty_reward";
    private final Map<UUID, UUID> bounty = new HashMap<>();
    private final Map<UUID, Integer> paid = new HashMap<>();

    public BountyHunter() {
        super("bountyhunter", "현상금 사냥꾼", Grade.SS, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "무작위 적 1명이 현상범으로 정해짐\n- 현상범: 나에게 발광으로 보이고 방향·거리가 표시됨\n- 현상범을 처치하면 최대 체력 +4, 근접 피해 +1 (최대 3번)\n- 처치하거나 현상범이 죽으면 새로 정해짐", SAME);
        Fx.onClear(() -> { bounty.clear(); paid.clear(); });
    }

    @Override
    public void onGain(Player p) {
        int n = paid.getOrDefault(p.getUniqueId(), 0);
        if (n > 0) Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, KEY, 4 * n, AttributeModifier.Operation.ADD_NUMBER);
        tick(10, this::track);
    }

    private void track(Player p) {
        if (!plugin().game().running()) return;
        UUID id = bounty.get(p.getUniqueId());
        Player t = id == null ? null : Bukkit.getPlayer(id);
        if (t == null || t.isDead() || !plugin().game().isAlive(t) || (t != p && plugin().game().allies(p, t))) { // 1.6.5: 잠깐 무적·유령 상태여도 현상범은 그대로
            List<Player> l = enemyPlayers(p);
            l.removeIf(q -> !plugin().game().isAlive(q));
            if (l.isEmpty()) { bounty.remove(p.getUniqueId()); return; }
            t = l.get(ThreadLocalRandom.current().nextInt(l.size()));
            bounty.put(p.getUniqueId(), t.getUniqueId());
            Msg.send(p, "§6새 현상범: §e" + t.getName());
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 0.8f);
        }
        Fx.glowFor(p, t, 0.7);
        if (t.getWorld() == p.getWorld()) Msg.bar(p, "§6현상범 §e" + t.getName() + " §f" + Fx.arrow(p, t.getLocation()) + " §7" + (int) p.getLocation().distance(t.getLocation()) + "칸");
    }

    @Override
    public void onKill(Player p, Player victim) {
        if (!victim.getUniqueId().equals(bounty.get(p.getUniqueId()))) return;
        bounty.remove(p.getUniqueId());
        int n = paid.getOrDefault(p.getUniqueId(), 0);
        if (n >= 3) return;
        paid.put(p.getUniqueId(), n + 1);
        Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, KEY, 4 * (n + 1), AttributeModifier.Operation.ADD_NUMBER);
        Msg.send(p, "§6현상금을 받았어요! §7(최대 체력 +4, 근접 피해 +1, " + (n + 1) + "/3)");
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { int n = paid.getOrDefault(p.getUniqueId(), 0); if (n > 0) e.setDamage(e.getDamage() + n); }

    @Override
    public void reset(Player p) { bounty.remove(p.getUniqueId()); paid.remove(p.getUniqueId()); Attrs.remove(p, Attribute.GENERIC_MAX_HEALTH, KEY); }
}
