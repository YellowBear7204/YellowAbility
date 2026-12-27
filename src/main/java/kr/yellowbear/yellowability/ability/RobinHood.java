package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/** 로빈 후드 (A, 1.6.0): 화살로 맞힌 적의 좋은 효과(흡수 체력·이로운 물약 효과)를 내가 가져옴, 같은 적에게는 10초에 1번 */
public class RobinHood extends Ability {
    static final Set<PotionEffectType> GOOD = Set.of(PotionEffectType.SPEED, PotionEffectType.HASTE, PotionEffectType.STRENGTH, PotionEffectType.JUMP_BOOST,
            PotionEffectType.REGENERATION, PotionEffectType.RESISTANCE, PotionEffectType.FIRE_RESISTANCE, PotionEffectType.WATER_BREATHING, PotionEffectType.INVISIBILITY,
            PotionEffectType.NIGHT_VISION, PotionEffectType.HEALTH_BOOST, PotionEffectType.SATURATION, PotionEffectType.LUCK, PotionEffectType.SLOW_FALLING,
            PotionEffectType.CONDUIT_POWER, PotionEffectType.DOLPHINS_GRACE, PotionEffectType.HERO_OF_THE_VILLAGE);
    private final Map<String, Long> last = new HashMap<>();

    public RobinHood() {
        super("robinhood", "로빈 후드", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "화살로 맞힌 적의 좋은 효과를 훔침\n- 흡수 체력과 이로운 물약 효과를 내가 가져옴\n- 같은 적에게는 10초에 1번", SAME);
    }

    @Override
    public List<ItemStack> giveItems() { return new ArrayList<>(List.of(new ItemStack(Material.BOW), new ItemStack(Material.ARROW, 64))); }

    @Override
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof LivingEntity t) || t == p) return;
        String k = p.getUniqueId() + ":" + t.getUniqueId();
        long now = System.currentTimeMillis();
        if (now - last.getOrDefault(k, 0L) < 10_000) return;
        boolean took = false;
        for (PotionEffect pe : new ArrayList<>(t.getActivePotionEffects())) {
            if (!GOOD.contains(pe.getType()) || pe.isAmbient() || pe.isInfinite()) continue; // 1.6.5: 능력이 늘 주는 효과(1초마다 다시 걸림)는 뺏지 않음
            t.removePotionEffect(pe.getType());
            p.addPotionEffect(pe);
            took = true;
        }
        double abs = t.getAbsorptionAmount();
        if (abs > 0) {
            t.setAbsorptionAmount(0);
            Fx.attr(p, Attribute.GENERIC_MAX_ABSORPTION, "robin_loot", abs, AttributeModifier.Operation.ADD_NUMBER, 30);
            p.setAbsorptionAmount(Math.min(p.getAttribute(Attribute.GENERIC_MAX_ABSORPTION).getValue(), p.getAbsorptionAmount() + abs));
            took = true;
        }
        if (!took) return;
        last.put(k, now);
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1, 0), 12, 0.3, 0.6, 0.3, 0);
    }
}
