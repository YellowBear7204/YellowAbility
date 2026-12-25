package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 철벽 (C): 근접 피해 감소, 위험할 때 자동으로 저항 */
public class IronWall extends Ability {
    private final Map<UUID, Long> readyAt = new HashMap<>();

    public IronWall() {
        super("ironwall", "철벽", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 30,
                "체력 30% 이하가 되면 저항 I (5초 동안)\n- 30초에 한 번만 저절로 걸림",
                "받는 근접 피해 15% 감소");
    }

    @Override
    public int duration() { return 5; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) { return false; }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (melee(e))
            e.setDamage(e.getDamage() * 0.85);
        Bukkit.getScheduler().runTask(plugin(), () -> guard(p)); // 피해가 들어간 뒤 체력을 확인
    }

    private void guard(Player p) {
        if (!holds(p) || p.isDead() || p.getHealth() > p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue() * 0.3) return;
        long now = System.currentTimeMillis();
        if (readyAt.getOrDefault(p.getUniqueId(), 0L) > now) return;
        readyAt.put(p.getUniqueId(), now + cooldown * 1000L);
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, duration() * 20, 0));
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1f, 0.8f);
        kr.yellowbear.yellowability.Msg.bar(p, "§b" + name() + " §f발동! §7(저항 I 5초)");
    }

    @Override
    public void reset(Player p) {
        if (readyAt.remove(p.getUniqueId()) != null) p.removePotionEffect(PotionEffectType.RESISTANCE);
    }
}
