package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 이무기 (L, 1.6.0): 플레이어 3명을 처치하면 용이 됨. 그 전: 근접 피해 -1 / 그 뒤: 최대 체력 +10, 근접 피해 +3, 화염 피해 없음. 전체 알림 */
public class Imugi extends Ability {
    static final String HP = "imugi_dragon";
    private final Map<UUID, Integer> kills = new HashMap<>();

    public Imugi() {
        super("imugi", "이무기", Grade.SS, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "플레이어를 3명 처치하면 용이 됨\n- 용이 되기 전: 근접 피해 -1\n- 용이 된 뒤: 최대 체력 +10, 근접 피해 +3, 화염 피해 없음\n- 전체 알림: \"(닉네임)님이 용이 되어 승천했습니다.\"", SAME);
    }

    boolean dragon(Player p) { return kills.getOrDefault(p.getUniqueId(), 0) >= 3; }

    @Override
    public void onGain(Player p) { if (dragon(p)) Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, HP, 10, AttributeModifier.Operation.ADD_NUMBER); }

    @Override
    public void onKill(Player p, Player victim) {
        int k = kills.merge(p.getUniqueId(), 1, Integer::sum);
        if (k != 3) return;
        Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, HP, 10, AttributeModifier.Operation.ADD_NUMBER);
        tellAll(p, "§b" + p.getName() + "님이 용이 되어 승천했습니다.");
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.5f, 1.2f);
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { e.setDamage(dragon(p) ? e.getDamage() + 3 : Math.max(0, e.getDamage() - 1)); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!dragon(p)) return;
        switch (e.getCause()) { case FIRE, FIRE_TICK, HOT_FLOOR, CAMPFIRE, LAVA -> { e.setCancelled(true); p.setFireTicks(0); } default -> { } }
    }

    @Override
    public void reset(Player p) { kills.remove(p.getUniqueId()); Attrs.remove(p, Attribute.GENERIC_MAX_HEALTH, HP); }
}
