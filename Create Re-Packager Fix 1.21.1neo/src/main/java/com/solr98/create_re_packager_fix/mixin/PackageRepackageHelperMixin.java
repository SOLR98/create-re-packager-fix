package com.solr98.create_re_packager_fix.mixin;

import java.util.ArrayList;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.packager.repackager.PackageRepackageHelper;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts.CraftingEntry;
import com.solr98.create_re_packager_fix.Config;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * 修复 Create 重打包机刷物品漏洞（1.21.1 / Create 6.0.10）：<br>
 * 官方 {@link PackageRepackageHelper#repackBasedOnRecipes} 在库存不足以完成任意一次合成时
 * （{@code packagesToCreate == 0}）仍会生成一个 count=0 的包裹条目，而
 * {@code PackagerBlockEntity.tick()} 先输出后判断（{@code heldBox = entry.stack.copy()} 在
 * {@code count--} 之前），导致 count=0 的包裹被当成 1 个实物输出，凭空复制整套配方材料。
 * 本 Mixin 复刻 AI 修复版逻辑（两阶段）：
 * <ol>
 *   <li>阶段一：先检查全部配方材料是否充足（{@code getCountOf <= 0} 则整轮中断，不消耗任何材料）；</li>
 *   <li>阶段二：全部充足后统一扣减库存（{@code summary.add(stack, -1)}），避免部分消耗吞掉玩家材料；</li>
 *   <li>仅统计实际有库存支撑的尝试次数，{@code packagesToCreate == 0} 时不生成包裹（堵住 count=0 白嫖）。</li>
 *   <li>构建包裹内容时跳过空槽并合并重复材料，兼容 Create: Extra Gauges 的 3x3 以上配方；
 *       合并后仍无法装入 9 格时跳过该条目，避免原料凭空消失。</li>
 * </ol>
 */
@Mixin(PackageRepackageHelper.class)
public abstract class PackageRepackageHelperMixin {

    @Inject(method = "repackBasedOnRecipes", at = @At("HEAD"), cancellable = true, remap = false)
    private void crpf$fixMissingInventoryCheck(InventorySummary summary, PackageOrderWithCrafts order,
        String address, RandomSource r, CallbackInfoReturnable<List<BigItemStack>> cir) {

        if (order.orderedCrafts().isEmpty())
            return;

        List<BigItemStack> packages = new ArrayList<>();

        int slots = Config.packageSlots();

        for (CraftingEntry entry : order.orderedCrafts()) {
            List<ItemStack> contents = crpf$buildPackageContents(entry.pattern().stacks(), slots);
            if (contents.isEmpty() || contents.size() > slots)
                continue;

            // 先构建并回读校验包裹，容量与配置/实际一致时才继续，避免配置错误导致丢料
            ItemStack box = crpf$createBox(contents, slots);
            if (box == null)
                continue;

            // 在库存副本上边检查边扣减，确认实际可合成次数；原库存保持不动（事务性）。
            InventorySummary probe = summary.copy();
            int packagesToCreate = 0;

            Crafts:
            for (int i = 0; i < entry.count(); i++) {
                for (BigItemStack required : entry.pattern().stacks()) {
                    if (required.stack.isEmpty())
                        continue;
                    if (probe.getCountOf(required.stack) <= 0)
                        break Crafts;
                    probe.add(required.stack, -1);
                }
                packagesToCreate++;
            }

            if (packagesToCreate == 0)
                continue;

            // 全部充足后按确认次数统一扣减，避免部分消耗与同物品重复扣成负数
            for (int i = 0; i < packagesToCreate; i++)
                for (BigItemStack required : entry.pattern().stacks())
                    if (!required.stack.isEmpty())
                        summary.add(required.stack, -1);

            PackageItem.setOrder(box, r.nextInt(), 0, true, 0, true,
                PackageOrderWithCrafts.singleRecipe(entry.pattern().stacks()));
            packages.add(new BigItemStack(box, packagesToCreate));
        }

        cir.setReturnValue(packages);
    }

    private static List<ItemStack> crpf$buildPackageContents(List<BigItemStack> pattern, int capacity) {
        List<ItemStack> slots = new ArrayList<>();
        for (BigItemStack required : pattern)
            if (!required.stack.isEmpty())
                slots.add(required.stack.copyWithCount(1));
        if (slots.size() <= capacity)
            return slots;

        List<ItemStack> merged = new ArrayList<>();
        for (ItemStack stack : slots) {
            int remaining = stack.getCount();
            for (ItemStack existing : merged) {
                if (!ItemStack.isSameItemSameComponents(existing, stack))
                    continue;
                int room = existing.getMaxStackSize() - existing.getCount();
                if (room <= 0)
                    continue;
                int moved = Math.min(room, remaining);
                existing.grow(moved);
                remaining -= moved;
                if (remaining == 0)
                    break;
            }
            while (remaining > 0) {
                int moved = Math.min(stack.getMaxStackSize(), remaining);
                merged.add(stack.copyWithCount(moved));
                remaining -= moved;
            }
        }
        return merged;
    }

    private static ItemStack crpf$createBox(List<ItemStack> contents, int capacity) {
        ItemStackHandler target = new ItemStackHandler(capacity);
        for (int slot = 0; slot < contents.size(); slot++)
            target.setStackInSlot(slot, contents.get(slot));

        ItemStack box = PackageItem.containing(target);
        ItemStackHandler restored;
        try {
            restored = PackageItem.getContents(box);
        } catch (RuntimeException e) {
            return null;
        }

        int expected = 0;
        for (ItemStack stack : contents)
            expected += stack.getCount();
        int actual = 0;
        for (int slot = 0; slot < restored.getSlots(); slot++) {
            ItemStack stack = restored.getStackInSlot(slot);
            if (!stack.isEmpty())
                actual += stack.getCount();
        }
        return actual == expected ? box : null;
    }
}
