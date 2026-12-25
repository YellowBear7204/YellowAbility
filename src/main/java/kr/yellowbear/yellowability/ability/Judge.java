package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 심판자 (GOD): 체력을 쓰면서 타격마다 번개 피해를 더하는 모드를 켜고 끔 */
public class Judge extends Ability {
    private final Map<UUID, BukkitTask> on = new HashMap<>();

    public Judge() {
        super("judge", "심판자", Grade.GOD, Kind.ACTIVE, Effect.MANUAL, Trigger.RIGHT_CLICK, 3,
                "심판 모드를 켜고 끔\n- 켜면 근접 타격마다 피해 +6 + 번개\n- 번개는 보이기만 함 (따로 피해 없음)\n- 대신 2초마다 체력 1 소모\n- 체력 2 이하면 꺼지고, 켤 수도 없음",
                "최대 체력 +4");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (on.containsKey(p.getUniqueId())) { off(p, "§7심판 모드를 껐어요."); return true; }
        if (p.getHealth() <= 2) { Msg.send(p, "§c체력이 너무 적어서 심판 모드를 켤 수 없어요."); return false; }
        on.put(p.getUniqueId(), Bukkit.getScheduler().runTaskTimer(plugin(), () -> drain(p), 40L, 40L));
        Msg.send(p, "§6심판 모드를 켰어요. §72초마다 체력이 1씩 줄어요.");
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 0.6f, 1.4f);
        return true;
    }

    private void drain(Player p) {
        if (!holds(p) || p.isDead()) { off(p, null); return; }
        if (p.getHealth() > 2) p.setHealth(Math.max(1, p.getHealth() - 1));
        if (p.getHealth() <= 2) off(p, "§c체력이 부족해서 심판 모드가 꺼졌어요.");
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!on.containsKey(p.getUniqueId())) return;
        e.setDamage(e.getDamage() + 6);
        e.getEntity().getWorld().strikeLightningEffect(e.getEntity().getLocation());
    }

    private void off(Player p, String msg) {
        BukkitTask t = on.remove(p.getUniqueId());
        if (t == null) return;
        t.cancel();
        if (msg != null) Msg.send(p, msg);
    }

    @Override
    public void onGain(Player p) {
        Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, "judge_health", 4, AttributeModifier.Operation.ADD_NUMBER);
    }

    @Override
    public void reset(Player p) {
        off(p, null);
        Attrs.remove(p, Attribute.GENERIC_MAX_HEALTH, "judge_health");
    }
}
