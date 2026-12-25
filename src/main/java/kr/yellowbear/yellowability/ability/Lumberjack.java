package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 나무꾼 (S, 1.3.3): 도끼로 때리면 피해 +3. Minecraft 1.8 전투(옛날전투)가 꺼져 있으면 도끼 공격 속도를 검(1.6)과 같게 */
public class Lumberjack extends Ability {
    static final double BONUS = 3, SWORD_SPEED = 1.6;
    static final String KEY = "lumberjack_speed";
    private final Map<UUID, BukkitTask> watch = new HashMap<>();

    public Lumberjack() {
        super("lumberjack", "나무꾼", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "도끼로 타격 시 피해 +3\n- Minecraft 1.8 버전 꺼져있을 시,\n  도끼 공격 속도를 검 공격 속도로 변경", SAME);
    }

    @Override
    public String usage() { return "도끼 타격 시"; }

    /** 1.3.3: 철 도끼 1개 (기본 무장에 도끼가 있으면 더 주지 않음, 무장이 꺼져 있으면 줌) */
    @Override
    public java.util.List<ItemStack> giveItems() { return new java.util.ArrayList<>(java.util.List.of(new ItemStack(org.bukkit.Material.IRON_AXE, 1))); }

    static boolean axe(ItemStack it) { return it != null && it.getType().name().endsWith("_AXE"); }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (axe(p.getInventory().getItemInMainHand())) e.setDamage(e.getDamage() + BONUS);
    }

    @Override
    public void onGain(Player p) {
        reset(p);
        // 0.2초마다: 옛날전투가 꺼져 있고 도끼를 들었으면 공격 속도를 검과 같게 (1.6), 아니면 원래대로
        watch.put(p.getUniqueId(), Bukkit.getScheduler().runTaskTimer(plugin(), () -> {
            if (!p.isOnline() || !plugin().abilities().has(p, this)) { reset(p); return; }
            boolean want = !plugin().getConfig().getBoolean("옛날전투", true) && axe(p.getInventory().getItemInMainHand());
            AttributeInstance in = p.getAttribute(Attribute.GENERIC_ATTACK_SPEED);
            if (in == null) return;
            double mine = 0;
            for (AttributeModifier m : in.getModifiers()) if (m.getKey().getKey().equals(KEY)) mine += m.getAmount();
            double add = want ? Math.max(0, SWORD_SPEED - (in.getValue() - mine)) : 0;
            if (Math.abs(add - mine) < 1e-6) return;
            if (add <= 0) Attrs.remove(p, Attribute.GENERIC_ATTACK_SPEED, KEY);
            else Attrs.add(p, Attribute.GENERIC_ATTACK_SPEED, KEY, add, AttributeModifier.Operation.ADD_NUMBER);
        }, 1L, 4L));
    }

    @Override
    public void reset(Player p) {
        BukkitTask t = watch.remove(p.getUniqueId());
        if (t != null) t.cancel();
        Attrs.remove(p, Attribute.GENERIC_ATTACK_SPEED, KEY);
    }
}
