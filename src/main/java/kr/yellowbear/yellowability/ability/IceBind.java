package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/**
 * 얼음 여왕 (1.3.2, 옛 빙결. id freeze 그대로).
 * 철괴 좌클릭: 바라보는 적을 3초 동안 얼림 + 피해 6. 철괴 우클릭: 주변 바닥을 5초 동안 단단한 얼음으로.
 * 얼음 위의 자신은 재생 I·넉백 저항 50%·근접 피해 +40%, 얼음 위의 적은 점프 못 함·이동 속도 -50%. 두 기술은 쿨타임 50초를 함께 씀.
 */
public class IceBind extends Ability {
    static final double HIT = 6, RADIUS = 12, MELEE_UP = 0.4, KB_RES = 0.5, SLOW = 0.5;
    static final int FIELD_SEC = 5, FREEZE_TICKS = 60;
    static final String JUMP = "icequeen_jump", SPEED = "icequeen_speed", KB = "icequeen_kb";

    public IceBind() {
        super("freeze", "얼음 여왕", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.LEFT_CLICK, 50, 0,
                "철괴 좌클릭: 바라보는 적(최대 20칸)을 3초 동안 얼려 그 자리에 꼼짝 못 하게 하고(고개 돌리기·능력 사용만 됨, 일반 공격·활 쏘기는 막힘) 피해 6. 직접 때려도 발동. 철괴 우클릭: 주변 12칸 바닥을 5초 동안 단단한 얼음으로 바꿈. 얼음 위의 자신은 재생 I·넉백 저항 50%·근접 피해 40% 증가, 얼음 위의 적은 점프할 수 없고 이동 속도 50% 감소. 두 기술은 쿨타임을 함께 씀",
                "구속에 걸리지 않음");
    }

    @Override
    public boolean triggers(Trigger how) { return how == Trigger.RIGHT_CLICK || how == Trigger.LEFT_CLICK || how == Trigger.HIT; }

    @Override
    public String usage() { return "철괴 좌클릭 / 철괴 우클릭"; }

    /** 우클릭(얼음 바닥)만 5초 지속. 좌클릭은 바로 끝남 */
    @Override
    public int duration() { return usedBy() == Trigger.RIGHT_CLICK ? FIELD_SEC : 0; }

    @Override
    public String durationText() { return "없음(좌클릭), " + FIELD_SEC + "초(우클릭)"; }

    /** 지금 깔린 얼음 바닥 (쓴 사람 → 블록) */
    private final Map<UUID, TempBlocks.Set> fields = new HashMap<>();
    /** 얼음 위라서 속성을 건 적 */
    private final Map<UUID, java.util.Set<UUID>> slowed = new HashMap<>();

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        return usedBy() == Trigger.RIGHT_CLICK ? field(p) : freeze(p, target);
    }

    private boolean freeze(Player p, LivingEntity target) {
        LivingEntity t = aim(p, target, 20);
        if (t == null) t = aim(p, null, 20, 1.2); // 움직이는 상대는 조금 빗나가게 겨눠도 인정
        if (t == null) return fail(p, "20칸 안에 바라보는 적이 없어요");
        hurt(p, t, HIT);
        if (!t.isDead()) Freezer.freezeIce(p, List.of(t), FREEZE_TICKS);
        t.getWorld().spawnParticle(Particle.SNOWFLAKE, t.getLocation().add(0, 1, 0), 60, 0.5, 0.9, 0.5, 0.02);
        t.getWorld().spawnParticle(Particle.BLOCK, t.getLocation().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0, Material.ICE.createBlockData());
        t.getWorld().playSound(t.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
        return true;
    }

    /** 우클릭: 반지름 12칸 바닥 윗면을 단단한 얼음으로 5초 */
    private boolean field(Player p) {
        clearField(p);
        TempBlocks.Set s = new TempBlocks.Set();
        var w = p.getWorld();
        int cx = p.getLocation().getBlockX(), cy = p.getLocation().getBlockY(), cz = p.getLocation().getBlockZ();
        var ice = Material.PACKED_ICE.createBlockData();
        for (int x = -(int) RADIUS; x <= RADIUS; x++) for (int z = -(int) RADIUS; z <= RADIUS; z++) {
            if (x * x + z * z > RADIUS * RADIUS) continue;
            for (int y = cy + 3; y >= cy - 4; y--) { // 위에서부터 처음 만나는 바닥 (윗칸이 비어 있는 막힌 블록)
                Block b = w.getBlockAt(cx + x, y, cz + z);
                if (b.getType().isSolid() && b.getType().isOccluding() && b.getRelative(0, 1, 0).isPassable()) { s.put(b, ice); break; }
            }
        }
        if (s.size() == 0) return fail(p, "얼릴 바닥이 없어요");
        fields.put(p.getUniqueId(), s);
        activate(p, FIELD_SEC);
        w.playSound(p.getLocation(), Sound.BLOCK_GLASS_PLACE, 1.5f, 0.5f);
        w.playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT_FREEZE, 1.2f, 0.7f);
        repeat(p, 2, FIELD_SEC * 10, i -> {
            boolean me = onIce(p, s);
            // 재생은 남은 시간이 50틱의 배수일 때 회복하므로, 계속 덮어쓰지 않고 거의 끝났을 때만 다시 검 (2.6초 = 52틱)
            var rg = p.getPotionEffect(PotionEffectType.REGENERATION);
            if (me && (rg == null || (rg.getAmplifier() == 0 && rg.getDuration() <= 3))) buff(p, PotionEffectType.REGENERATION, 2.6, 1);
            else if (!me && rg != null && rg.getAmplifier() == 0 && rg.getDuration() <= 52) p.removePotionEffect(PotionEffectType.REGENERATION); // 얼음 밖으로 나가면 바로 끝
            if (me) Attrs.add(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, KB, KB_RES, AttributeModifier.Operation.ADD_NUMBER); else Attrs.remove(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, KB);
            java.util.Set<UUID> mine = slowed.computeIfAbsent(p.getUniqueId(), k -> new HashSet<>());
            java.util.Set<UUID> now = new HashSet<>();
            for (LivingEntity t : enemies(p, RADIUS + 4)) if (onIce(t, s)) now.add(t.getUniqueId());
            for (UUID u : new ArrayList<>(mine)) if (!now.contains(u)) { unslow(u); mine.remove(u); }
            for (UUID u : now) { mine.add(u);
                var e = org.bukkit.Bukkit.getEntity(u);
                if (e instanceof LivingEntity t) {
                    Attrs.add(t, Attribute.GENERIC_JUMP_STRENGTH, JUMP, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
                    Attrs.add(t, Attribute.GENERIC_MOVEMENT_SPEED, SPEED, -SLOW, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
                }
            }
            if (i % 5 == 0) for (int k = 0; k < 40; k++) {
                double a = Math.random() * Math.PI * 2, d = Math.sqrt(Math.random()) * RADIUS;
                w.spawnParticle(Particle.SNOWFLAKE, p.getLocation().clone().add(Math.cos(a) * d, 0.3, Math.sin(a) * d), 1, 0.1, 0.1, 0.1, 0);
            }
            if (i >= FIELD_SEC * 10 - 1) { clearField(p); return false; }
            return true;
        });
        // 능력을 잃거나 죽어서 반복이 일찍 멈춰도 얼음이 남지 않게
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (fields.get(p.getUniqueId()) == s) clearField(p); }, FIELD_SEC * 20L + 4);
        return true;
    }

    /** 발밑(0.6칸 아래)이 이 얼음인지 */
    private static boolean onIce(LivingEntity t, TempBlocks.Set s) {
        if (t.isDead() || !t.isValid()) return false;
        for (double x : new double[]{-0.3, 0, 0.3}) for (double z : new double[]{-0.3, 0, 0.3})
            if (s.contains(t.getLocation().add(x, -0.6, z).getBlock())) return true;
        return false;
    }

    private static void unslow(UUID u) {
        var e = org.bukkit.Bukkit.getEntity(u);
        if (e instanceof LivingEntity t) { Attrs.remove(t, Attribute.GENERIC_JUMP_STRENGTH, JUMP); Attrs.remove(t, Attribute.GENERIC_MOVEMENT_SPEED, SPEED); }
    }

    private void clearField(Player p) {
        TempBlocks.Set s = fields.remove(p.getUniqueId());
        if (s != null) s.restore();
        java.util.Set<UUID> m = slowed.remove(p.getUniqueId());
        if (m != null) for (UUID u : m) unslow(u);
        Attrs.remove(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, KB);
        var rg = p.getPotionEffect(PotionEffectType.REGENERATION);
        if (s != null && rg != null && rg.getAmplifier() == 0 && rg.getDuration() <= 52) p.removePotionEffect(PotionEffectType.REGENERATION);
    }

    /** 얼음 위에서 근접 피해 +40% */
    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        TempBlocks.Set s = fields.get(p.getUniqueId());
        if (s != null && onIce(p, s)) e.setDamage(e.getDamage() * (1 + MELEE_UP));
    }

    @Override
    public java.util.Set<PotionEffectType> immune() { return java.util.Set.of(PotionEffectType.SLOWNESS); }

    @Override
    public void reset(Player p) { Freezer.release(p); clearField(p); }
}
