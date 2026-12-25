package kr.yellowbear.yellowability.ability;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

/** 사냥꾼의 표식 (A): 표식과 추가 피해 */
public class Hunter extends Ability {
    public Hunter() {
        super("huntersmark", "사냥꾼의 표식", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.LEFT_CLICK, 25, 8,
                "적에게 표식을 새김 (최대 40칸, 8초 동안)\n- 적: 발광\n- 그 적에게 주는 근접·화살 피해 25% 증가\n- 바라보는 적만, 벽 너머는 안 됨", null);
    }

    private final Map<UUID, UUID> marked = new HashMap<>();

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 40);
        if (t == null) return fail(p, "40칸 안에 바라보는 적이 없어요");
        marked.put(p.getUniqueId(), t.getUniqueId());
        activate(p, duration());
        effect(t, PotionEffectType.GLOWING, duration(), 1);
        t.getWorld().playSound(t.getLocation(), Sound.BLOCK_BELL_USE, 1f, 1.6f);
        p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 1f, 1.6f);
        return true;
    }

    private void more(Player p, EntityDamageByEntityEvent e) {
        if (active(p) && e.getEntity().getUniqueId().equals(marked.get(p.getUniqueId()))) e.setDamage(e.getDamage() * 1.25);
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { more(p, e); }

    @Override
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) { more(p, e); }

    @Override
    public void forget(UUID u) { super.forget(u); marked.remove(u); }
}
