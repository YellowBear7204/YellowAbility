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

/** 데메테르 (S): 덩굴 속박 */
public class Demeter extends Ability {
    public Demeter() {
        super("demeter", "데메테르", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, 5,
                "주변 적을 덩굴로 묶고 원목으로 가둠 (8칸 안)\n- 맞은 적: 피해 5 + 3초 동안 이동·점프 불가 + 채굴 피로 V\n- 적 둘레와 머리 위를 참나무 원목으로 막음\n- 원목은 빈 곳에만 생기고 3초 뒤 사라짐\n- 나: 재생 II 5초", "풀·이끼·잎·경작지·농작물 위에 서면 재생 I");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        List<LivingEntity> l = enemies(p, 8);
        Freezer.freeze(p, l, 60);
        for (LivingEntity t : l) { hurt(p, t, 5); cage(p, t); } // 1.1.1: 피해 5 + 원목 감옥
        buff(p, PotionEffectType.REGENERATION, duration(), 2);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AZALEA_LEAVES_PLACE, 1.5f, 0.6f);
        repeat(p, 4, 15, i -> {
            for (LivingEntity t : l) if (!t.isDead()) for (int a = 0; a < 8; a++)
                t.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, t.getLocation().add(Math.cos(a * Math.PI / 4 + i * 0.4) * 0.7, (i % 5) * 0.4, Math.sin(a * Math.PI / 4 + i * 0.4) * 0.7), 1, 0, 0, 0, 0);
            return true;
        });
        return true;
    }

    @Override
    public void onSecond(Player p, long sec) {
        Block at = p.getLocation().getBlock(), under = p.getLocation().subtract(0, 0.2, 0).getBlock();
        Material m = under.getType();
        if (!(m == Material.GRASS_BLOCK || m == Material.MOSS_BLOCK || m == Material.FARMLAND || m == Material.SHORT_GRASS || m == Material.TALL_GRASS || Tag.LEAVES.isTagged(m) || Tag.CROPS.isTagged(at.getType()))) return;
        var now = p.getPotionEffect(PotionEffectType.REGENERATION);
        if (now == null || now.getDuration() < 5) buff(p, PotionEffectType.REGENERATION, 5.2, 1); // 매초 새로 걸면 회복이 너무 자주 되므로 끝날 때만
    }

    /** 1.1.1: 적 둘레(발·머리 높이 8칸)와 머리 위를 참나무 원목으로. 원래 비어 있던 곳만, 3초 뒤 원래대로 (경기 끝 복원 목록에도)
     *  1.6.5: 다른 사람이 서 있는 칸은 비움 (몸속에 원목이 생겨 숨 막히던 것), 임시 블록이라 부술 수 없고 원목이 떨어지지 않음 */
    private final java.util.Map<java.util.UUID, java.util.List<TempBlocks.Set>> logs = new java.util.HashMap<>();

    private void cage(Player p, LivingEntity t) {
        Block c = t.getLocation().getBlock();
        TempBlocks.Set set = new TempBlocks.Set();
        java.util.Collection<org.bukkit.entity.Entity> near = t.getWorld().getNearbyEntities(t.getLocation(), 3, 4, 3, e -> e instanceof LivingEntity && e != t);
        for (int dy = 0; dy <= 2; dy++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (dy < 2 && dx == 0 && dz == 0) continue; // 가운데(적이 서 있는 곳)는 비움
            if (dy == 2 && (dx != 0 || dz != 0)) continue; // 위는 머리 위 한 칸
            Block b = c.getRelative(dx, dy, dz);
            if (!b.isPassable() || b.isLiquid()) continue;
            boolean taken = false;
            for (org.bukkit.entity.Entity e : near) if (e.getBoundingBox().overlaps(org.bukkit.util.BoundingBox.of(b))) { taken = true; break; }
            if (!taken) set.put(b, Material.OAK_LOG.createBlockData());
        }
        logs.computeIfAbsent(p.getUniqueId(), k -> new java.util.ArrayList<>()).add(set);
        t.getWorld().playSound(t.getLocation(), Sound.BLOCK_WOOD_PLACE, 1.2f, 0.8f);
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), () -> { var all = logs.get(p.getUniqueId()); if (all == null || all.remove(set)) set.restore(); }, 60L);
    }

    @Override
    public void reset(Player p) { Freezer.release(p); var l = logs.remove(p.getUniqueId()); if (l != null) l.forEach(TempBlocks.Set::restore); }
}
