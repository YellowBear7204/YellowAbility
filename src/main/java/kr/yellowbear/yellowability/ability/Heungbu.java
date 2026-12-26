package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

import java.util.concurrent.ThreadLocalRandom;

/** 흥부 (B, 1.6.0): 철괴 우클릭 = 박을 타서 선물 1개: 황금 사과 (30%) / 체력 6 회복 (30%) / 힘 I 10초 (20%) / 신속 II 10초 (15%) / 꽝: 도깨비가 나와 나에게 피해 2 (5%) */
public class Heungbu extends Ability {
    public Heungbu() {
        super("heungbu", "흥부", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 45, 0,
                "박을 타서 나온 선물 1개를 받음 (무작위)\n- 황금 사과 1개 (30%)\n- 체력 6 회복 (30%)\n- 힘 I 10초 (20%)\n- 신속 II 10초 (15%)\n- 꽝: 도깨비가 나와 나에게 피해 2 (5%)",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        double r = ThreadLocalRandom.current().nextDouble() * 100;
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_PUMPKIN_CARVE, 1.5f, 0.8f);
        if (r < 30) { for (ItemStack left : p.getInventory().addItem(new ItemStack(Material.GOLDEN_APPLE)).values()) p.getWorld().dropItem(p.getLocation(), left); Msg.send(p, "§6박에서 황금 사과가 나왔어요!"); }
        else if (r < 60) { heal(p, 6); Msg.send(p, "§a박에서 약초가 나왔어요! §7(체력 6 회복)"); }
        else if (r < 80) { buff(p, PotionEffectType.STRENGTH, 10, 1); Msg.send(p, "§c박에서 힘이 솟아요! §7(힘 I 10초)"); }
        else if (r < 95) { buff(p, PotionEffectType.SPEED, 10, 2); Msg.send(p, "§b박에서 바람이 나왔어요! §7(신속 II 10초)"); }
        else {
            p.setNoDamageTicks(0);
            p.damage(2);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_EVOKER_PREPARE_ATTACK, 1.5f, 1.4f);
            Msg.send(p, "§8꽝! 박에서 도깨비가 나와 때렸어요 §7(피해 2)");
        }
        return true;
    }
}
