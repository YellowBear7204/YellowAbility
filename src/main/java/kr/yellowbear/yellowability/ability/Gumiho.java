package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 구미호 (L, 1.6.0): 철괴 우클릭 뒤 5초 안의 다음 근접 타격으로 간을 빼먹음: 대상 최대 체력 -2, 내 최대 체력 +2 (경기 끝까지).
 * 같은 대상은 1번만, 합쳐서 최대 +10. 패시브: 밤에 신속 I
 */
public class Gumiho extends Ability {
    static final String MINE = "gumiho_liver", THEIRS = "gumiho_eaten";
    private final Map<UUID, Set<UUID>> eaten = new HashMap<>();

    public Gumiho() {
        super("gumiho", "구미호", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 40, 0,
                "5초 안의 다음 근접 타격으로 적 플레이어의 간을 빼먹음\n- 맞은 적: 최대 체력 2를 빼앗김 (경기 끝까지)\n- 나: 빼앗은 만큼 최대 체력 +2\n- 같은 대상에게는 1번만, 합쳐서 최대 +10",
                "밤에 신속 I");
    }

    @Override
    public String usage() { return "철괴 우클릭 후 근접 타격"; }

    @Override
    public void onGain(Player p) { tick(20, q -> { if (night(q.getWorld().getTime())) buff(q, PotionEffectType.SPEED, 2, 1); }); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, 5);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_FOX_SCREECH, 1f, 0.8f);
        Msg.bar(p, "§d5초 안에 근접 타격으로 간을 빼먹어요");
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!active(p) || !(e.getEntity() instanceof Player t)) return;
        Set<UUID> got = eaten.computeIfAbsent(p.getUniqueId(), k -> new HashSet<>());
        if (got.contains(t.getUniqueId())) { Msg.bar(p, "§7이 적의 간은 이미 먹었어요"); return; }
        double mine = Fx.attrAmount(p, MINE);
        if (mine >= 10) { deactivate(p); Msg.bar(p, "§7더 빼앗을 수 없어요 (최대 +10)"); return; }
        deactivate(p);
        got.add(t.getUniqueId());
        Fx.attr(t, Attribute.GENERIC_MAX_HEALTH, THEIRS, Fx.attrAmount(t, THEIRS) - 2, AttributeModifier.Operation.ADD_NUMBER, 0);
        Fx.attr(p, Attribute.GENERIC_MAX_HEALTH, MINE, mine + 2, AttributeModifier.Operation.ADD_NUMBER, 0);
        t.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, t.getLocation().add(0, 1, 0), 10, 0.3, 0.4, 0.3, 0.1);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_FOX_EAT, 1.2f, 0.8f);
    }

    @Override
    public void reset(Player p) { deactivate(p); eaten.remove(p.getUniqueId()); Fx.unattr(p, MINE); }
}
