package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** 철퇴 (A) 1.3.7: 철퇴 타격 1초 이동 불가, 철퇴 우클릭 떠오르기(높이 3·10칸, 철괴 우클릭으로 바꿈, 쿨 따로), 내려찍기 1초 이동 불가 (피해는 마크 그대로) */
public class Maul extends Ability {
    public Maul() {
        super("mace", "철퇴", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.HIT, 15, org.bukkit.Material.MACE,
                "철퇴 타격: 맞은 적 1초 동안 이동 불가\n- 걷기·점프만 막음 (공격·능력은 쓸 수 있음)\n철퇴 우클릭: 공중으로 떠오름 (기본 3칸)\n- 쿨타임 15초 (철퇴 타격과 따로)\n- 떠오른 뒤 첫 착지 낙하 피해 없음\n철괴 우클릭: 떠오르는 높이 3칸·10칸 바꾸기\n철퇴 내려찍기: 맞은 적 1초 동안 이동 불가\n- 떨어지며 철퇴로 타격하면 발동, 쿨타임 없음", null);
    }

    @Override
    public String itemName() { return "철퇴"; }

    @Override
    public String usage() { return "철퇴 타격 / 철퇴 우클릭"; }

    @Override
    public java.util.List<org.bukkit.inventory.ItemStack> giveItems() {
        return new java.util.ArrayList<>(java.util.List.of(new org.bukkit.inventory.ItemStack(org.bukkit.Material.MACE, 1))); // 1.2.0: 철괴 1 지급 없앰 (기본 무장 철괴로 높이 바꾸기)
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (target == null) return false;
        stun(target);
        target.getWorld().playSound(target.getLocation(), Sound.ITEM_MACE_SMASH_GROUND, 1f, 0.9f);
        return true;
    }

    private final java.util.Map<java.util.UUID, Long> launched = new java.util.HashMap<>();

    /** 1초 동안 걷기·점프 불가 (밀려나는 것은 그대로, 능력·공격은 가능) */
    private final java.util.Map<java.util.UUID, Long> stunEnd = new java.util.HashMap<>();

    private void stun(LivingEntity target) {
        double f = Fx.factor(target, "root"); // 1.6.5: 근성(절반)·탈로스(안 걸림) 같은 이동 불가 줄이기를 따름
        if (f <= 0) return;
        long ticks = Math.max(1, Math.round(20 * f));
        long end = System.currentTimeMillis() + ticks * 50;
        stunEnd.put(target.getUniqueId(), end); // 1.3.1: 1초 안에 다시 기절시키면 앞 기절의 해제가 뒤 기절을 일찍 풀던 것
        Attrs.add(target, org.bukkit.attribute.Attribute.GENERIC_MOVEMENT_SPEED, "mace_stun", -1, org.bukkit.attribute.AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        Attrs.add(target, org.bukkit.attribute.Attribute.GENERIC_JUMP_STRENGTH, "mace_stun", -1, org.bukkit.attribute.AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            if (!stunEnd.remove(target.getUniqueId(), end)) return; // 그 뒤에 다시 기절함
            Attrs.remove(target, org.bukkit.attribute.Attribute.GENERIC_MOVEMENT_SPEED, "mace_stun");
            Attrs.remove(target, org.bukkit.attribute.Attribute.GENERIC_JUMP_STRENGTH, "mace_stun");
        }, ticks);
    }

    /** 마크 철퇴 내려찍기(떨어지며 철퇴로 타격)가 맞으면 1초 이동 불가 (피해는 마크 그대로). 쿨타임 없음 */
    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        float fall = p.getFallDistance();
        if (p.getInventory().getItemInMainHand().getType() != org.bukkit.Material.MACE || fall <= 1.5f) return;
        if (e.getEntity() instanceof LivingEntity t) { stun(t); t.getWorld().spawnParticle(org.bukkit.Particle.CRIT, t.getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.1); }
    }

    // ── 떠오르기 (철퇴 우클릭) · 높이 바꾸기 (철괴 우클릭) ──
    static final int LIFT_COOL = 15;
    private final java.util.Map<java.util.UUID, Long> liftReady = new java.util.HashMap<>();
    private final java.util.Map<java.util.UUID, Integer> height = new java.util.HashMap<>();
    private boolean listening;

    @Override
    public void onSecond(Player p, long sec) {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new Lift(), plugin());
    }

    /** 철퇴 능력자가 원하는 높이만큼 정확히 떠오르는 속도 */
    private static double speedFor(int blocks) { return blocks >= 10 ? 1.35 : 0.7; }

    final class Lift implements org.bukkit.event.Listener {
        @org.bukkit.event.EventHandler(ignoreCancelled = false)
        public void onRight(org.bukkit.event.player.PlayerInteractEvent e) {
            var act = e.getAction();
            if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || (act != org.bukkit.event.block.Action.RIGHT_CLICK_AIR && act != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK)) return;
            Player p = e.getPlayer();
            if (plugin().abilities().skillOf(p) != Maul.this || !plugin().game().canUseAbility(p)) return;
            var m = p.getInventory().getItemInMainHand().getType();
            java.util.UUID u = p.getUniqueId();
            if (m == org.bukkit.Material.IRON_INGOT) {
                int h = height.getOrDefault(u, 3) == 3 ? 10 : 3;
                height.put(u, h);
                kr.yellowbear.yellowability.Msg.bar(p, "§e떠오르기 높이: §f" + h + "칸");
                p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, h == 10 ? 1.4f : 0.9f);
                return;
            }
            if (m != org.bukkit.Material.MACE) return;
            if (plugin().abilities().muted(p) || TimeLock.locked(p)) return;
            long now = System.currentTimeMillis(), ready = liftReady.getOrDefault(u, 0L);
            if (ready > now) { kr.yellowbear.yellowability.Msg.bar(p, "§c떠오르기 쿨타임 " + (int) Math.ceil((ready - now) / 1000.0) + "초 남음"); return; }
            int h = height.getOrDefault(u, 3);
            liftReady.put(u, now + LIFT_COOL * 1000L);
            launched.put(u, now + 8000);
            Bukkit.getScheduler().runTask(plugin(), () -> { if (p.isOnline() && !p.isDead()) { p.setVelocity(new Vector(p.getVelocity().getX(), speedFor(h), p.getVelocity().getZ())); p.setFallDistance(0); } });
            p.getWorld().spawnParticle(org.bukkit.Particle.CLOUD, p.getLocation(), 15, 0.3, 0.1, 0.3, 0.05);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1f, 1f);
            kr.yellowbear.yellowability.Msg.bar(p, "§b떠오르기 §f" + h + "칸! §7(쿨타임 " + LIFT_COOL + "초)");
        }
    }

    /** 떠오른 뒤 첫 착지 낙하 피해 없음 */
    @Override
    public void onDamaged(Player p, org.bukkit.event.entity.EntityDamageEvent e) {
        if (e.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.FALL) return;
        Long until = launched.remove(p.getUniqueId());
        if (until != null && until > System.currentTimeMillis()) e.setCancelled(true);
    }

    /** 1.3.1: 다음 판으로 떠오르기 쿨타임·높이가 넘어가지 않게 */
    @Override
    public void reset(Player p) { java.util.UUID u = p.getUniqueId(); launched.remove(u); liftReady.remove(u); height.remove(u); }
}
