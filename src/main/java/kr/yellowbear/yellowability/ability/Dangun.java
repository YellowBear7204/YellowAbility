package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

/** 단군 (L, 1.6.0): 철괴 우클릭 = 세 신하를 차례로 (풍백: 10칸 적 피해 5 + 밀침 / 우사: 체력 8 회복 + 나쁜 효과 없앰 / 운사: 12칸 적 피해 7 + 어둠 4초). 패시브: 최대 체력 +2 */
public class Dangun extends Ability {
    static final String[] NAME = {"풍백", "우사", "운사"};
    private final Map<UUID, Integer> turn = new HashMap<>();

    public Dangun() {
        super("dangun", "단군", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "세 신하를 차례로 부름 (쓸 때마다 다음 신하)\n- 풍백: 10칸 안의 적 피해 5 + 멀리 밀려남\n- 우사: 내 체력 8 회복 + 나쁜 효과 없앰\n- 운사: 12칸 안의 적 피해 7 + 어둠 4초\n- 다음 차례인 신하가 화면 아래에 보임",
                "최대 체력 +2");
        Fx.onClear(turn::clear);
    }

    @Override
    public void onGain(Player p) {
        Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, "dangun_hp", 2, AttributeModifier.Operation.ADD_NUMBER);
        tick(40, q -> { if (plugin().abilities().cooldownLeft(q) == 0 && plugin().game().canUseAbility(q)) Msg.bar(q, "§e다음 신하: §f" + NAME[turn.getOrDefault(q.getUniqueId(), 0)]); });
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        int n = turn.getOrDefault(p.getUniqueId(), 0);
        switch (n) {
            case 0 -> {
                p.getWorld().spawnParticle(Particle.GUST, p.getLocation().add(0, 1, 0), 12, 3, 0.5, 3, 0);
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 2f, 0.8f);
                for (LivingEntity t : enemies(p, 10)) {
                    hurt(p, t, 5);
                    Vector d = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                    if (d.lengthSquared() < 0.01) d = p.getLocation().getDirection().setY(0);
                    shove(p, t, d.normalize().multiply(2.0).setY(0.6));
                }
            }
            case 1 -> {
                heal(p, 8);
                for (PotionEffect e : new ArrayList<>(p.getActivePotionEffects())) if (Fx.bad(e.getType())) p.removePotionEffect(e.getType());
                p.getWorld().spawnParticle(Particle.FALLING_WATER, p.getLocation().add(0, 2.5, 0), 60, 1, 0.3, 1, 0);
                p.getWorld().playSound(p.getLocation(), Sound.WEATHER_RAIN, 1.5f, 1.2f);
            }
            default -> {
                p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 2, 0), 60, 4, 1, 4, 0.02);
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 1.4f);
                for (LivingEntity t : enemies(p, 12)) { hurt(p, t, 7); effect(t, PotionEffectType.DARKNESS, 4, 1); }
            }
        }
        Msg.send(p, "§e" + NAME[n] + "§f을(를) 불렀어요. §7다음: " + NAME[(n + 1) % 3]);
        turn.put(p.getUniqueId(), (n + 1) % 3);
        return true;
    }

    @Override
    public void reset(Player p) { turn.remove(p.getUniqueId()); Attrs.remove(p, Attribute.GENERIC_MAX_HEALTH, "dangun_hp"); }
}
