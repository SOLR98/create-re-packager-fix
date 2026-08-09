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
import net.minecraftforge.items.ItemStackHandler;

/**
 * 修复 Create 6.0.8 重打包机刷包裹漏洞：<br>
 * 官方发布的 6.0.8 jar 中 {@link PackageRepackageHelper#repackBasedOnRecipes} 不校验库存是否
 * 拥有配方所需原料，直接按订单数量生成包裹（库存不足也会凭空产出），导致物品复制。
 * 本 Mixin 复刻开发版源码中已修复的逻辑：
 * <ol>
 *   <li>每次尝试前校验库存（{@code summary.getCountOf <= 0} 则中止本次配方）；</li>
 *   <li>按次扣减库存（{@code summary.add(stack, -1)}）；</li>
 *   <li>仅统计实际有库存支撑的尝试次数。</li>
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
                for (BigItemStack required : entry.pattern().stacks()) {
                    if (required.stack.isEmpty())
                        continue;
                    if (summary.getCountOf(required.stack) <= 0)
                        break Crafts;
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
