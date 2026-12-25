package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 도박사 (B): 다이아몬드로 때리면 30% 상대 즉사, 70% 자신 사망 (1.3.3) */
public class Gambler extends Ability {
    public Gambler() {
        super("gambler", "도박사", Grade.B, Kind.PASSIVE, Effect.INSTANT, null, 0, 0,
                "다이아몬드를 들고 적 플레이어를 때리면 도박\n- 30% 확률로 상대 즉사, 70% 확률로 내가 사망\n- 다이아몬드는 써도 없어지지 않음\n- 버리거나 상자에 넣을 수 없고 죽어도 안 떨어짐", SAME);
    }

    @Override
    public String usage() { return "다이아몬드 타격 (자동)"; } // 1.3.1

    private final Random rnd = new Random();
    /** 1.3.3: 성공 확률(%) 40 → 30 */
    static final int WIN = 30;

    @Override
    public boolean usesItem(Material m) { return m == Material.DIAMOND; }

    @Override
    public String itemName() { return "다이아몬드"; }

    @Override
    public List<ItemStack> giveItems() { return new ArrayList<>(List.of(kr.yellowbear.yellowability.BoundItems.bind(new ItemStack(Material.DIAMOND, 1)))); } // 1.2.1: 버릴 수 없고 죽어도 안 떨어짐

    /** 직접 근접 타격만 (같은 팀·무적 시간은 여기까지 오지 않음) */
    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player t) || p.getInventory().getItemInMainHand().getType() != Material.DIAMOND) return;
        if (plugin().game().invincible(t) || plugin().game().invincible(p)) return;
        if (rnd.nextInt(100) < WIN) {
            e.setDamage(100000); // 상대 즉사 (처치는 도박사에게)
            t.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, t.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.2);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.4f);
            Msg.send(p, "§a도박 성공! §f" + t.getName() + "님 즉사");
        } else {
            e.setCancelled(true); // 때리지 못하고 자신이 쓰러짐
            Msg.send(p, "§c도박 실패! 자신이 쓰러졌어요");
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 0.8f);
            Bukkit.getScheduler().runTask(plugin(), () -> { if (!p.isDead()) { p.setNoDamageTicks(0); p.damage(100000); } });
        }
    }
}
