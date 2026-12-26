package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.*;

/** 타임캡슐 (C, 1.6.0): 철괴 우클릭 = 체력 4를 땅에 묻음 (4 이하면 못 묻음). 25초가 지난 뒤 우클릭하면 체력 8 회복. 죽으면 묻은 체력은 사라짐 */
public class TimeCapsule extends Ability {
    private final Map<UUID, Long> buried = new HashMap<>();
    private boolean listening;

    public TimeCapsule() {
        super("timecapsule", "타임캡슐", Grade.C, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "체력 4를 땅에 묻고 나중에 꺼내 씀\n- 묻고 25초가 지난 뒤 우클릭하면 체력 8 회복\n- 체력 4 이하면 묻을 수 없음\n- 죽으면 묻은 체력은 사라짐",
                null);
        Fx.onClear(buried::clear);
    }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler public void onDeath(PlayerDeathEvent e) { buried.remove(e.getEntity().getUniqueId()); }
        }, plugin());
    }

    /** 묻어 둔 게 있으면 쿨타임과 상관없이 꺼내기 시도 */
    @Override
    public boolean recast(Player p) {
        Long at = buried.get(p.getUniqueId());
        if (at == null) return false;
        long left = at + 25_000 - System.currentTimeMillis();
        if (left > 0) { Msg.bar(p, "§7아직 꺼낼 수 없어요. " + (left + 999) / 1000 + "초 남음"); return true; }
        buried.remove(p.getUniqueId());
        heal(p, 8);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_ROOTED_DIRT_BREAK, 1.5f, 1.2f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.6f);
        Msg.bar(p, "§a타임캡슐을 꺼냈어요! §7(체력 8 회복)");
        return true;
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (p.getHealth() <= 4) return fail(p, "체력이 4보다 많아야 묻을 수 있어요");
        p.setHealth(p.getHealth() - 4);
        buried.put(p.getUniqueId(), System.currentTimeMillis());
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_ROOTED_DIRT_PLACE, 1.5f, 0.8f);
        Msg.bar(p, "§e체력 4를 묻었어요. 25초 뒤 우클릭하면 8로 돌아와요");
        return true;
    }

    @Override
    public void reset(Player p) { buried.remove(p.getUniqueId()); }
}
