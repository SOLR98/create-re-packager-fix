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

        for (CraftingEntry entry : order.orderedCrafts()) {
            int packagesToCreate = 0;

            Crafts:
            for (int i = 0; i < entry.count(); i++) {
                // 阶段一：先检查所有配方材料是否充足（NBT 完全匹配），任一不足则整轮中断且不消耗任何材料
                boolean canCreate = true;
                for (BigItemStack required : entry.pattern().stacks()) {
                    if (required.stack.isEmpty())
                        continue;
                    if (summary.getCountOf(required.stack) <= 0) {
                        canCreate = false;
                        break;
                    }
                }
                if (!canCreate)
                    break Crafts;
                // 阶段二：全部充足后统一扣减库存，避免部分消耗
                for (BigItemStack required : entry.pattern().stacks()) {
                    if (required.stack.isEmpty())
                        continue;
                    summary.add(required.stack, -1);
                }
                packagesToCreate++;
            }

            if (packagesToCreate == 0)
                continue;

            ItemStackHandler target = new ItemStackHandler(PackageItem.SLOTS);
            List<BigItemStack> stacks = entry.pattern().stacks();
            for (int slot = 0; slot < Math.min(stacks.size(), target.getSlots()); slot++)
                target.setStackInSlot(slot, stacks.get(slot).stack.copyWithCount(1));

            ItemStack box = PackageItem.containing(target);
            PackageItem.setOrder(box, r.nextInt(), 0, true, 0, true,
                PackageOrderWithCrafts.singleRecipe(entry.pattern().stacks()));
            packages.add(new BigItemStack(box, packagesToCreate));
        }

        cir.setReturnValue(packages);
    }
}
