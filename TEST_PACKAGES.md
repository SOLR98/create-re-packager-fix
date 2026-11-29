# Create: Re-Packager Fix — 测试包裹手册

验证用异常/正常包裹清单。所有包裹通过 `/give` 获取后**投入重打包机链接的容器**（经 stock_link），观察输出。

## 漏洞行为速查

| 场景 | 官方 6.0.8/6.0.10（未修复） | 本模组（修复后） |
|---|---|---|
| 库存充足 | 正常输出 N 个包裹 | 同 |
| 库存完全为 0 | 白嫖 1 个含整套配方材料的包裹 | 输出 0 个 |
| 部分材料不足 | 吞材料 + 白嫖整套 | 材料退回（普通打包归还），输出 0 个配方包裹 |

---

## 一、1.20.1 Forge（NBT 格式）

### 变体 1：空库存 + 钻石配方 Count:64（核心漏洞用例）

```
/give @p create:cardboard_package_12x12{Items:{Size:9,Items:[]},Fragment:{OrderId:123456,LinkIndex:0,IsFinalLink:1b,Index:0,IsFinal:1b,OrderContext:{OrderedStacks:{Entries:[]},OrderedCrafts:[{Pattern:{Entries:[{Item:{id:"minecraft:diamond",Count:1},Amount:1}]},Count:64}]}}}
```

- 修复前：输出 1 个含钻石的包裹（刷物品）
- 修复后：0 输出

### 变体 2：空库存 + 整套多材料配方（复制整套配方）

```
/give @p create:cardboard_package_12x12{Items:{Size:9,Items:[]},Fragment:{OrderId:111111,LinkIndex:0,IsFinalLink:1b,Index:0,IsFinal:1b,OrderContext:{OrderedStacks:{Entries:[]},OrderedCrafts:[{Pattern:{Entries:[{Item:{id:"minecraft:iron_ingot",Count:1},Amount:1},{Item:{id:"minecraft:quartz",Count:1},Amount:1},{Item:{id:"minecraft:oak_planks",Count:1},Amount:1}]},Count:64}]}}}
```

- 修复前：输出 1 个包裹（铁锭+石英+木板 各 1）
- 修复后：0 输出

### 变体 3：NBT 变体材料（绕过 getCountOf 的 NBT 匹配）

```
/give @p create:cardboard_package_12x12{Items:{Size:9,Items:[{Slot:0,id:"minecraft:iron_ingot",Count:1}]},Fragment:{OrderId:222222,LinkIndex:0,IsFinalLink:1b,Index:0,IsFinal:1b,OrderContext:{OrderedStacks:{Entries:[]},OrderedCrafts:[{Pattern:{Entries:[{Item:{id:"minecraft:iron_ingot",Count:1,tag:{custom:"x"}},Amount:1}]},Count:64}]}}}
```

- 库存是普通铁锭，配方材料带 `{custom:"x"}` NBT → `getCountOf` 永远匹配不上
- 修复前：输出 1 个带 NBT 铁锭的包裹
- 修复后：0 输出

### 变体 4：库存 1 套材料 + Count:64（正常输出对照组）

```
/give @p create:cardboard_package_12x12{Items:{Size:9,Items:[{Slot:0,id:"minecraft:iron_ingot",Count:1},{Slot:1,id:"minecraft:quartz",Count:1},{Slot:2,id:"minecraft:oak_planks",Count:1}]},Fragment:{OrderId:444444,LinkIndex:0,IsFinalLink:1b,Index:0,IsFinal:1b,OrderContext:{OrderedStacks:{Entries:[]},OrderedCrafts:[{Pattern:{Entries:[{Item:{id:"minecraft:iron_ingot",Count:1},Amount:1},{Item:{id:"minecraft:quartz",Count:1},Amount:1},{Item:{id:"minecraft:oak_planks",Count:1},Amount:1}]},Count:64}]}}}
```

- 修复前后一致：合成 1 次 → 输出 1 个包裹（材料守恒）

### 变体 5：库存 3 套材料 + Count:3（数量输出验证）

```
/give @p create:cardboard_package_12x12{Items:{Size:9,Items:[{Slot:0,id:"minecraft:iron_ingot",Count:3},{Slot:1,id:"minecraft:quartz",Count:3},{Slot:2,id:"minecraft:oak_planks",Count:3}]},Fragment:{OrderId:555555,LinkIndex:0,IsFinalLink:1b,Index:0,IsFinal:1b,OrderContext:{OrderedStacks:{Entries:[]},OrderedCrafts:[{Pattern:{Entries:[{Item:{id:"minecraft:iron_ingot",Count:1},Amount:1},{Item:{id:"minecraft:quartz",Count:1},Amount:1},{Item:{id:"minecraft:oak_planks",Count:1},Amount:1}]},Count:3}]}}}
```

- 修复前后一致：输出 3 个包裹

### 变体 6：多配方混合（一正常一异常）

```
/give @p create:cardboard_package_12x12{Items:{Size:9,Items:[{Slot:0,id:"minecraft:iron_ingot",Count:2},{Slot:1,id:"minecraft:quartz",Count:2},{Slot:2,id:"minecraft:oak_planks",Count:2}]},Fragment:{OrderId:666666,LinkIndex:0,IsFinalLink:1b,Index:0,IsFinal:1b,OrderContext:{OrderedStacks:{Entries:[]},OrderedCrafts:[{Pattern:{Entries:[{Item:{id:"minecraft:iron_ingot",Count:1},Amount:1},{Item:{id:"minecraft:quartz",Count:1},Amount:1},{Item:{id:"minecraft:oak_planks",Count:1},Amount:1}]},Count:2},{Pattern:{Entries:[{Item:{id:"minecraft:diamond",Count:1},Amount:1}]},Count:64}]}}}
```

- 配方 A（铁锭+石英+木板，Count:2）：库存够 → 正常输出 2 个
- 配方 B（钻石，Count:64）：库存无 → 修复前白嫖 1 个钻石包裹；修复后 0 个

### 变体 7：部分材料不足（验证材料退回，两阶段修复特性）

```
/give @p create:cardboard_package_12x12{Items:{Size:9,Items:[{Slot:0,id:"minecraft:iron_ingot",Count:1},{Slot:1,id:"minecraft:quartz",Count:1}]},Fragment:{OrderId:777777,LinkIndex:0,IsFinalLink:1b,Index:0,IsFinal:1b,OrderContext:{OrderedStacks:{Entries:[]},OrderedCrafts:[{Pattern:{Entries:[{Item:{id:"minecraft:iron_ingot",Count:1},Amount:1},{Item:{id:"minecraft:quartz",Count:1},Amount:1},{Item:{id:"minecraft:oak_planks",Count:1},Amount:1}]},Count:64}]}}}
```

- 库存只有铁锭+石英（缺木板）
- 修复前：扣 2 材料 + 白嫖 1 个整套包裹
- 修复后：0 个配方包裹；铁锭+石英**退回**（被 Repack 循环打成普通包裹输出，材料不丢失）

---

## 二、1.21.1 NeoForge（Data Components 格式）

> 注意：`ordered_stacks` 必须**非空**（`PackageOrderWithCrafts.isEmpty()` 只检查 ordered_stacks，为空会被 `repack()` 丢弃订单上下文）

### 变体 1：空库存 + 钻石配方 Count:64（核心漏洞用例）

```
/give @p create:cardboard_package_12x12[create:package_contents=[],create:package_order_data={order_id:123456,link_index:0,is_final_link:1b,fragment_index:0,is_final:1b,order_context:{ordered_stacks:{entries:[{item_stack:{id:"minecraft:iron_ingot",count:1},count:1}]},ordered_crafts:[{pattern:{entries:[{item_stack:{id:"minecraft:diamond",count:1},count:1}]},count:64}]}}]
```

- 修复前：输出 1 个含钻石的包裹
- 修复后：0 输出

### 变体 2：库存 1 套材料 + Count:64（正常输出对照组）

```
/give @p create:cardboard_package_12x12[create:package_contents=[{item:{id:"minecraft:iron_ingot",count:1},slot:0},{item:{id:"minecraft:quartz",count:1},slot:1},{item:{id:"minecraft:oak_planks",count:1},slot:2}],create:package_order_data={order_id:654321,link_index:0,is_final_link:1b,fragment_index:0,is_final:1b,order_context:{ordered_stacks:{entries:[{item_stack:{id:"minecraft:iron_ingot",count:1},count:1}]},ordered_crafts:[{pattern:{entries:[{item_stack:{id:"minecraft:iron_ingot",count:1},count:1},{item_stack:{id:"minecraft:quartz",count:1},count:1},{item_stack:{id:"minecraft:oak_planks",count:1},count:1}]},count:64}]}}]
```

- 修复前后一致：合成 1 次 → 输出 1 个包裹

### 变体 3：部分材料不足（验证材料退回）

```
/give @p create:cardboard_package_12x12[create:package_contents=[{item:{id:"minecraft:iron_ingot",count:1},slot:0},{item:{id:"minecraft:quartz",count:1},slot:1}],create:package_order_data={order_id:777777,link_index:0,is_final_link:1b,fragment_index:0,is_final:1b,order_context:{ordered_stacks:{entries:[{item_stack:{id:"minecraft:iron_ingot",count:1},count:1}]},ordered_crafts:[{pattern:{entries:[{item_stack:{id:"minecraft:iron_ingot",count:1},count:1},{item_stack:{id:"minecraft:quartz",count:1},count:1},{item_stack:{id:"minecraft:oak_planks",count:1},count:1}]},count:64}]}}]
```

- 修复后：0 个配方包裹，铁锭+石英退回

---

## 三、宽配方 / Create: Extra Gauges 兼容用例

> 对应反馈：Extra Gauges 让工厂仪表产出 >3×3 的配方（条目 >9、含空占位、材料重复）。旧版重打包机重写逻辑会截断/错位，导致错误包裹与原料消失。以下用例验证「过滤空占位 + 合并重复材料 + 容量回读/跳过」。

### 1.20.1 Forge

#### 变体 8：宽配方 4 种材料各重复 3 次（12 槽，合并后 4 槽）

```
/give @p create:cardboard_package_12x12{Items:{Size:9,Items:[{Slot:0,id:"minecraft:iron_ingot",Count:3},{Slot:1,id:"minecraft:gold_ingot",Count:3},{Slot:2,id:"minecraft:copper_ingot",Count:3},{Slot:3,id:"minecraft:quartz",Count:3}]},Fragment:{OrderId:910001,LinkIndex:0,IsFinalLink:1b,Index:0,IsFinal:1b,OrderContext:{OrderedStacks:{Entries:[{Item:{id:"minecraft:diamond_pickaxe",Count:1},Amount:1}]},OrderedCrafts:[{Pattern:{Entries:[{Item:{id:"minecraft:iron_ingot",Count:1},Amount:1},{Item:{id:"minecraft:gold_ingot",Count:1},Amount:1},{Item:{id:"minecraft:copper_ingot",Count:1},Amount:1},{Item:{id:"minecraft:quartz",Count:1},Amount:1},{Item:{id:"minecraft:iron_ingot",Count:1},Amount:1},{Item:{id:"minecraft:gold_ingot",Count:1},Amount:1},{Item:{id:"minecraft:copper_ingot",Count:1},Amount:1},{Item:{id:"minecraft:quartz",Count:1},Amount:1},{Item:{id:"minecraft:iron_ingot",Count:1},Amount:1},{Item:{id:"minecraft:gold_ingot",Count:1},Amount:1},{Item:{id:"minecraft:copper_ingot",Count:1},Amount:1},{Item:{id:"minecraft:quartz",Count:1},Amount:1}]},Count:1}]}}}
```

- 期望：输出 1 个配方包裹，内容为 铁锭/金锭/铜锭/石英 各 3；材料守恒、可正常拆包。

#### 变体 9：去重后 >9 种材料（应跳过并退回）

```
/give @p create:cardboard_package_12x12{Items:{Size:9,Items:[{Slot:0,id:"minecraft:iron_ingot",Count:1},{Slot:1,id:"minecraft:gold_ingot",Count:1},{Slot:2,id:"minecraft:copper_ingot",Count:1},{Slot:3,id:"minecraft:quartz",Count:1},{Slot:4,id:"minecraft:oak_planks",Count:1},{Slot:5,id:"minecraft:stone",Count:1},{Slot:6,id:"minecraft:glass",Count:1},{Slot:7,id:"minecraft:brick",Count:1},{Slot:8,id:"minecraft:coal",Count:1}]},Fragment:{OrderId:910002,LinkIndex:0,IsFinalLink:1b,Index:0,IsFinal:1b,OrderContext:{OrderedStacks:{Entries:[{Item:{id:"minecraft:diamond_pickaxe",Count:1},Amount:1}]},OrderedCrafts:[{Pattern:{Entries:[{Item:{id:"minecraft:iron_ingot",Count:1},Amount:1},{Item:{id:"minecraft:gold_ingot",Count:1},Amount:1},{Item:{id:"minecraft:copper_ingot",Count:1},Amount:1},{Item:{id:"minecraft:quartz",Count:1},Amount:1},{Item:{id:"minecraft:oak_planks",Count:1},Amount:1},{Item:{id:"minecraft:stone",Count:1},Amount:1},{Item:{id:"minecraft:glass",Count:1},Amount:1},{Item:{id:"minecraft:brick",Count:1},Amount:1},{Item:{id:"minecraft:coal",Count:1},Amount:1},{Item:{id:"minecraft:redstone",Count:1},Amount:1}]},Count:64}]}}}
```

- 期望：不产出配方包裹（10 种 > 9 格），9 种材料以普通包裹退回，不复制、不丢料。
- 若把配置 `packageSlots` 调到 10（且拆包端支持更大包裹），则会改为正常产出配方包裹。

#### 变体 10：含空占位（Extra Gauges 宽配方对齐）

```
/give @p create:cardboard_package_12x12{Items:{Size:9,Items:[{Slot:0,id:"minecraft:iron_ingot",Count:2},{Slot:1,id:"minecraft:gold_ingot",Count:2},{Slot:2,id:"minecraft:copper_ingot",Count:1},{Slot:3,id:"minecraft:quartz",Count:1}]},Fragment:{OrderId:910003,LinkIndex:0,IsFinalLink:1b,Index:0,IsFinal:1b,OrderContext:{OrderedStacks:{Entries:[{Item:{id:"minecraft:diamond_pickaxe",Count:1},Amount:1}]},OrderedCrafts:[{Pattern:{Entries:[{Item:{id:"minecraft:air",Count:1},Amount:1},{Item:{id:"minecraft:iron_ingot",Count:1},Amount:1},{Item:{id:"minecraft:air",Count:1},Amount:1},{Item:{id:"minecraft:gold_ingot",Count:1},Amount:1},{Item:{id:"minecraft:air",Count:1},Amount:1},{Item:{id:"minecraft:copper_ingot",Count:1},Amount:1},{Item:{id:"minecraft:air",Count:1},Amount:1},{Item:{id:"minecraft:quartz",Count:1},Amount:1},{Item:{id:"minecraft:air",Count:1},Amount:1},{Item:{id:"minecraft:iron_ingot",Count:1},Amount:1},{Item:{id:"minecraft:air",Count:1},Amount:1},{Item:{id:"minecraft:gold_ingot",Count:1},Amount:1}]},Count:1}]}}}
```

- 期望：6 个 `minecraft:air` 占位被过滤，输出 1 个配方包裹，内容 铁锭 2 / 金锭 2 / 铜锭 1 / 石英 1。

### 1.21.1 NeoForge

> `ordered_stacks` 必须非空；`item_stack:{id:"minecraft:air",count:1}` 表示空占位。

#### 变体 8：宽配方 4 种材料各重复 3 次（12 槽，合并后 4 槽）

```
/give @p create:cardboard_package_12x12[create:package_contents=[{item:{id:"minecraft:iron_ingot",count:3},slot:0},{item:{id:"minecraft:gold_ingot",count:3},slot:1},{item:{id:"minecraft:copper_ingot",count:3},slot:2},{item:{id:"minecraft:quartz",count:3},slot:3}],create:package_order_data={order_id:920001,link_index:0,is_final_link:1b,fragment_index:0,is_final:1b,order_context:{ordered_stacks:{entries:[{item_stack:{id:"minecraft:diamond_pickaxe",count:1},count:1}]},ordered_crafts:[{pattern:{entries:[{item_stack:{id:"minecraft:iron_ingot",count:1},count:1},{item_stack:{id:"minecraft:gold_ingot",count:1},count:1},{item_stack:{id:"minecraft:copper_ingot",count:1},count:1},{item_stack:{id:"minecraft:quartz",count:1},count:1},{item_stack:{id:"minecraft:iron_ingot",count:1},count:1},{item_stack:{id:"minecraft:gold_ingot",count:1},count:1},{item_stack:{id:"minecraft:copper_ingot",count:1},count:1},{item_stack:{id:"minecraft:quartz",count:1},count:1},{item_stack:{id:"minecraft:iron_ingot",count:1},count:1},{item_stack:{id:"minecraft:gold_ingot",count:1},count:1},{item_stack:{id:"minecraft:copper_ingot",count:1},count:1},{item_stack:{id:"minecraft:quartz",count:1},count:1}]},count:1}]}}]
```

- 期望：输出 1 个配方包裹，内容为 铁锭/金锭/铜锭/石英 各 3；材料守恒、可正常拆包。

#### 变体 9：去重后 >9 种材料（应跳过并退回）

```
/give @p create:cardboard_package_12x12[create:package_contents=[{item:{id:"minecraft:iron_ingot",count:1},slot:0},{item:{id:"minecraft:gold_ingot",count:1},slot:1},{item:{id:"minecraft:copper_ingot",count:1},slot:2},{item:{id:"minecraft:quartz",count:1},slot:3},{item:{id:"minecraft:oak_planks",count:1},slot:4},{item:{id:"minecraft:stone",count:1},slot:5},{item:{id:"minecraft:glass",count:1},slot:6},{item:{id:"minecraft:brick",count:1},slot:7},{item:{id:"minecraft:coal",count:1},slot:8}],create:package_order_data={order_id:920002,link_index:0,is_final_link:1b,fragment_index:0,is_final:1b,order_context:{ordered_stacks:{entries:[{item_stack:{id:"minecraft:diamond_pickaxe",count:1},count:1}]},ordered_crafts:[{pattern:{entries:[{item_stack:{id:"minecraft:iron_ingot",count:1},count:1},{item_stack:{id:"minecraft:gold_ingot",count:1},count:1},{item_stack:{id:"minecraft:copper_ingot",count:1},count:1},{item_stack:{id:"minecraft:quartz",count:1},count:1},{item_stack:{id:"minecraft:oak_planks",count:1},count:1},{item_stack:{id:"minecraft:stone",count:1},count:1},{item_stack:{id:"minecraft:glass",count:1},count:1},{item_stack:{id:"minecraft:brick",count:1},count:1},{item_stack:{id:"minecraft:coal",count:1},count:1},{item_stack:{id:"minecraft:redstone",count:1},count:1}]},count:64}]}}]
```

- 期望：不产出配方包裹（10 种 > 9 格），9 种材料以普通包裹退回，不复制、不丢料。

#### 变体 10：含空占位（Extra Gauges 宽配方对齐）

```
/give @p create:cardboard_package_12x12[create:package_contents=[{item:{id:"minecraft:iron_ingot",count:2},slot:0},{item:{id:"minecraft:gold_ingot",count:2},slot:1},{item:{id:"minecraft:copper_ingot",count:1},slot:2},{item:{id:"minecraft:quartz",count:1},slot:3}],create:package_order_data={order_id:920003,link_index:0,is_final_link:1b,fragment_index:0,is_final:1b,order_context:{ordered_stacks:{entries:[{item_stack:{id:"minecraft:diamond_pickaxe",count:1},count:1}]},ordered_crafts:[{pattern:{entries:[{item_stack:{id:"minecraft:air",count:1},count:1},{item_stack:{id:"minecraft:iron_ingot",count:1},count:1},{item_stack:{id:"minecraft:air",count:1},count:1},{item_stack:{id:"minecraft:gold_ingot",count:1},count:1},{item_stack:{id:"minecraft:air",count:1},count:1},{item_stack:{id:"minecraft:copper_ingot",count:1},count:1},{item_stack:{id:"minecraft:air",count:1},count:1},{item_stack:{id:"minecraft:quartz",count:1},count:1},{item_stack:{id:"minecraft:air",count:1},count:1},{item_stack:{id:"minecraft:iron_ingot",count:1},count:1},{item_stack:{id:"minecraft:air",count:1},count:1},{item_stack:{id:"minecraft:gold_ingot",count:1},count:1}]},count:1}]}}]
```

- 期望：6 个 `minecraft:air` 占位被过滤，输出 1 个配方包裹，内容 铁锭 2 / 金锭 2 / 铜锭 1 / 石英 1。

---

## 测试步骤

1. 放置：容器（存包裹）→ stock_link → 打包机 → 重打包机（与工厂仪表联动的标准物流布局）
2. `/give` 获取测试包裹，投入重打包机链接的容器
3. 观察重打包机输出：
   - 配方包裹（带配方材料的包裹）数量
   - 材料是否退回（普通包裹输出）
4. 对照"漏洞行为速查表"判定修复状态

## 参考

- 官方 issue：#8082（Item duplication, factory gauge + repackager）、#8046（multi-recipe dupe）、#8155（stacksize 64 dupe）
- 官方提交 `3e662789`（2025-03-16）只修复了配方材料数量异常（copyWithCount(1)），未修复 count=0 白嫖
