package com.factorycraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * CI only (-Dfactorycraft.selfTest=true): sets up a small scene in the sky for each
 * terrain machine, lets them run for 40 seconds and logs what they did.
 */
@EventBusSubscriber(modid = FactoryCraft.MOD_ID)
public final class TerrainSelfTest {
    private static final int START = 40;
    private static final int CHECK = START + 900;
    private static int ticks;
    private static BlockPos base;

    private TerrainSelfTest() {}

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (!Boolean.getBoolean("factorycraft.selfTest")) return;
        ticks++;
        ServerLevel level = event.getServer().overworld();
        try {
            if (ticks == START) setUp(level);
            if (ticks == START + 100) garageTest(level);
            if (ticks == START + 100) defenseMobs(level);
            if (ticks == START + 120) teleportTest(level);
            if (ticks == START + 300 || ticks == START + 600 || ticks == CHECK) check(level);
        } catch (RuntimeException e) {
            com.mojang.logging.LogUtils.getLogger().info("TERRAINTEST FAILED {}", e.toString());
        }
    }

    private static void powered(ServerLevel level, BlockPos machine, Block block) {
        level.setBlockAndUpdate(machine, block.defaultBlockState());
        level.setBlockAndUpdate(machine.above(), FactoryCraft.GENERATOR.value().defaultBlockState());
        if (level.getBlockEntity(machine.above()) instanceof Energy.Source generator) generator.setStored(100_000);
    }

    private static void box(ServerLevel level, BlockPos from, BlockPos to, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) level.setBlockAndUpdate(pos, state);
    }

    private static void setUp(ServerLevel level) {
        base = new BlockPos(64, level.getMaxY() - 60, 64);
        // Keep the test scenes ticking even with nobody around.
        for (int x = base.getX() - 16; x <= base.getX() + 336; x += 16) {
            for (int z = base.getZ() - 16; z <= base.getZ() + 16; z += 16) level.setChunkForced(x >> 4, z >> 4, true);
        }
        BlockState stone = Blocks.STONE.defaultBlockState();

        // Filler: a 9x9 stone floor 4 below it, to fill 3 deep with dirt.
        BlockPos filler = base;
        box(level, filler.offset(-4, -4, -4), filler.offset(4, -4, 4), stone);
        powered(level, filler, FactoryCraft.FILLER.value());
        if (level.getBlockEntity(filler) instanceof FillerBlockEntity be) {
            be.radius = 4;
            for (int i = 0; i < 4; i++) be.setItem(i, new ItemStack(Items.DIRT, 64));
        }

        // Leveller: a 3x3x3 stone heap next to it, above its level.
        BlockPos leveler = base.offset(40, 0, 0);
        box(level, leveler.offset(-1, -1, -4), leveler.offset(1, -1, 4), stone);
        box(level, leveler.offset(-1, 0, 2), leveler.offset(1, 2, 4), stone);
        powered(level, leveler, FactoryCraft.LEVELER.value());
        if (level.getBlockEntity(leveler) instanceof AreaMachineBlockEntity be) be.radius = 4;

        // Quarry: a 5x5x3 stone block under it.
        BlockPos quarry = base.offset(80, 0, 0);
        box(level, quarry.offset(-2, -3, -2), quarry.offset(2, -1, 2), stone);
        powered(level, quarry, FactoryCraft.QUARRY.value());
        if (level.getBlockEntity(quarry) instanceof AreaMachineBlockEntity be) be.radius = 2;

        // Drain: a 3x3 pool in a stone basin next to it.
        BlockPos drain = base.offset(120, 0, 0);
        box(level, drain.offset(-3, -2, -3), drain.offset(3, -2, 3), stone);
        box(level, drain.offset(-3, -1, -3), drain.offset(3, -1, 3), stone);
        box(level, drain.offset(1, -1, -1), drain.offset(3, -1, 1), Blocks.WATER.defaultBlockState());
        powered(level, drain, FactoryCraft.DRAIN.value());
        if (level.getBlockEntity(drain) instanceof AreaMachineBlockEntity be) be.radius = 4;

        // Builder: copy a 3x3x2 cobblestone/plank thing and build it again.
        BlockPos model = base.offset(160, 10, 0);
        box(level, model, model.offset(2, 0, 2), Blocks.COBBLESTONE.defaultBlockState());
        box(level, model.above(), model.offset(2, 1, 2), Blocks.OAK_PLANKS.defaultBlockState());
        Blueprint blueprint = Blueprint.capture(level, model, model.offset(2, 1, 2));
        ItemStack paper = new ItemStack(FactoryCraft.BLUEPRINT.value());
        if (blueprint != null) blueprint.writeTo(paper);
        setUpMaterials(level);
        setUpEnergy(level);
        setUpFarm(level);
        setUpLogistics(level);
        setUpDefense(level);
        setUpEnvironment(level);
        setUpEndgame(level);
        setUpResearch(level);
        BlockPos builder = base.offset(160, 0, 0);
        powered(level, builder, FactoryCraft.BUILDER.value());
        if (level.getBlockEntity(builder) instanceof BuilderBlockEntity be) {
            be.setItem(0, paper);
            be.setItem(1, new ItemStack(Items.COBBLESTONE, 16));
            be.setItem(2, new ItemStack(Items.OAK_PLANKS, 16));
        }
    }

    private static void setUpEnergy(ServerLevel level) {
        BlockPos turbine = base.offset(240, 0, 0);
        level.setBlockAndUpdate(turbine, FactoryCraft.HYDRO_TURBINE.value().defaultBlockState());
        level.setBlockAndUpdate(turbine.above(3), Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(base.offset(250, 0, 0), FactoryCraft.PHOTON_ARRAY.value().defaultBlockState());
        BlockPos refinery = base.offset(260, 0, 0);
        powered(level, refinery, FactoryCraft.REFINERY.value());
        if (level.getBlockEntity(refinery) instanceof RefineryBlockEntity be) be.setItem(0, new ItemStack(FactoryCraft.CRUDE_OIL.value(), 2));
        BlockPos fermenter = base.offset(270, 0, 0);
        powered(level, fermenter, FactoryCraft.FERMENTER.value());
        if (level.getBlockEntity(fermenter) instanceof FermenterBlockEntity be) be.setItem(0, new ItemStack(Items.WHEAT, 16));
        BlockPos generator = base.offset(280, 0, 0);
        level.setBlockAndUpdate(generator, FactoryCraft.GENERATOR.value().defaultBlockState());
        if (level.getBlockEntity(generator) instanceof GeneratorBlockEntity be) be.setItem(0, new ItemStack(FactoryCraft.BIOFUEL.value(), 1));
    }

    private static void setUpFarm(ServerLevel level) {
        BlockPos greenhouse = base.offset(290, 0, 0);
        powered(level, greenhouse, FactoryCraft.GREENHOUSE.value());
        if (level.getBlockEntity(greenhouse) instanceof AreaMachineBlockEntity be) be.radius = 4;
        for (int i = 0; i < 6; i++) {
            BlockPos soil = greenhouse.offset(-2 + i, -2, 2);
            level.setBlockAndUpdate(soil.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(soil, Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(soil.above(), ((net.minecraft.world.level.block.CropBlock) Blocks.WHEAT).getStateForAge(i < 3 ? 7 : 0));
        }
        BlockPos tank = base.offset(300, 0, 0);
        level.setBlockAndUpdate(tank.below(), FactoryCraft.FLUID_TANK.value().defaultBlockState());
        level.setBlockAndUpdate(tank, FactoryCraft.FLUID_TANK.value().defaultBlockState());
        FluidStorage.offer(level, tank, Direction.UP, net.minecraft.world.level.material.Fluids.WATER, 5000);
        var handler = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, tank, Direction.UP);
        if (handler != null) {
            try (var transaction = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                tankExtracted = handler.extract(net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.WATER), 2000, transaction);
                transaction.commit();
            }
        }
        BlockPos desalinator = base.offset(310, 0, 0);
        powered(level, desalinator, FactoryCraft.DESALINATOR.value());
        level.setBlockAndUpdate(desalinator.east(), FactoryCraft.FLUID_TANK.value().defaultBlockState());
        FluidStorage.offer(level, desalinator, Direction.WEST, net.minecraft.world.level.material.Fluids.WATER, 3000);
        BlockPos plant = base.offset(320, 0, 0);
        powered(level, plant, FactoryCraft.TREATMENT_PLANT.value());
        if (level.getBlockEntity(plant) instanceof AreaMachineBlockEntity be) be.radius = 4;
        box(level, plant.offset(-2, -2, -2), plant.offset(2, -2, 2), Blocks.STONE.defaultBlockState());
        box(level, plant.offset(-2, -1, 1), plant.offset(2, -1, 2), Nuclear.CONTAMINATED_SOIL.value().defaultBlockState());
        FluidStorage.offer(level, plant, Direction.WEST, net.minecraft.world.level.material.Fluids.WATER, 4000);
        BlockPos grate = base.offset(330, 0, 0);
        level.setBlockAndUpdate(grate.below(), FactoryCraft.FLUID_TANK.value().defaultBlockState());
        level.setBlockAndUpdate(grate, FactoryCraft.SEWER_GRATE.value().defaultBlockState());
        level.setBlockAndUpdate(grate.above(), Blocks.WATER.defaultBlockState());
    }

    private static int tankExtracted = -1;
    private static String storageResult = "";
    private static String garageResult = "";

    private static void setUpLogistics(ServerLevel level) {
        BlockPos row = base.offset(0, 0, 16);
        // Storage: terminal - cable - cable - chest, an industrial chest above the first cable.
        BlockPos terminal = row;
        level.setBlockAndUpdate(terminal, Logistics.STORAGE_TERMINAL.value().defaultBlockState());
        level.setBlockAndUpdate(terminal.east(), Logistics.DATA_CABLE.value().defaultBlockState());
        level.setBlockAndUpdate(terminal.east(2), Logistics.DATA_CABLE.value().defaultBlockState());
        level.setBlockAndUpdate(terminal.east(3), Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(terminal.east(3)) instanceof net.minecraft.world.Container chest) chest.setItem(0, new ItemStack(Items.IRON_INGOT, 10));
        level.setBlockAndUpdate(terminal.east().above(), FactoryCraft.INDUSTRIAL_CHEST.value().defaultBlockState());
        if (level.getBlockEntity(terminal.east().above()) instanceof net.minecraft.world.Container chest) chest.setItem(5, new ItemStack(Items.GOLD_INGOT, 5));
        StorageNetwork network = StorageNetwork.scan(level, terminal);
        int inventories = network.inventories();
        long iron = network.count(net.neoforged.neoforge.transfer.item.ItemResource.of(Items.IRON_INGOT));
        long gold = network.count(net.neoforged.neoforge.transfer.item.ItemResource.of(Items.GOLD_INGOT));
        ItemStack rest = network.insert(new ItemStack(Items.DIAMOND, 20));
        ItemStack taken = network.extract(net.neoforged.neoforge.transfer.item.ItemResource.of(Items.IRON_INGOT), 4);
        storageResult = "inventories=" + inventories + " iron=" + iron + " gold=" + gold + " insertRest=" + rest.getCount()
                + " diamonds=" + StorageNetwork.scan(level, terminal).count(net.neoforged.neoforge.transfer.item.ItemResource.of(Items.DIAMOND))
                + " extracted=" + taken.getCount() + " ironLeft=" + StorageNetwork.scan(level, terminal).count(net.neoforged.neoforge.transfer.item.ItemResource.of(Items.IRON_INGOT));

        // Drone delivery: port A -> port B, 40 blocks.
        BlockPos portA = row.offset(20, 0, 0);
        BlockPos portB = row.offset(60, 0, 0);
        powered(level, portA, Logistics.DRONE_PORT.value());
        powered(level, portB, Logistics.DRONE_PORT.value());
        if (level.getBlockEntity(portA) instanceof DronePortBlockEntity a) {
            a.setTarget(portB);
            a.dock();
            a.setItem(0, new ItemStack(Items.IRON_INGOT, 16));
            a.setItem(1, new ItemStack(Items.COAL, 8));
        }

        // Garage: park a cargo ship with coal in its hold, then take it out again.
        BlockPos garage = row.offset(80, 0, 0);
        box(level, garage.offset(-2, -1, -6), garage.offset(12, -1, 6), Blocks.STONE.defaultBlockState());
        powered(level, garage, Logistics.GARAGE.value());
        CargoShipEntity ship = Logistics.CARGO_SHIP.value().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (ship != null) {
            ship.setPos(garage.getX() + 6.5, garage.getY(), garage.getZ() + 0.5);
            ship.setItem(0, new ItemStack(Items.COAL, 3));
            level.addFreshEntity(ship);
        }

        // Cable car: two stations 30 blocks apart.
        BlockPos stationA = row.offset(100, 0, 0);
        BlockPos stationB = row.offset(130, 2, 0);
        level.setBlockAndUpdate(stationA, Logistics.CABLE_STATION.value().defaultBlockState());
        level.setBlockAndUpdate(stationB, Logistics.CABLE_STATION.value().defaultBlockState());
        if (level.getBlockEntity(stationA) instanceof CableStationBlockEntity sa && level.getBlockEntity(stationB) instanceof CableStationBlockEntity sb) {
            sa.link(stationB, true);
            sb.link(stationA, false);
            CableCarEntity.create(level, stationA, stationB);
        }
    }

    /** Later than the set-up, once the forced chunks have their entities loaded. */
    private static void garageTest(ServerLevel level) {
        BlockPos garage = base.offset(80, 0, 16);
        if (!(level.getBlockEntity(garage) instanceof GarageBlockEntity be)) return;
        java.util.List<CargoShipEntity> ships = level.getEntitiesOfClass(CargoShipEntity.class, new net.minecraft.world.phys.AABB(garage).inflate(12));
        String holdBefore = ships.isEmpty() ? "none" : ships.get(0).getItem(0).toString();
        if (!ships.isEmpty()) ships.get(0).setItem(1, new ItemStack(Items.REDSTONE, 7));
        String parked = be.parkNearest().getString();
        ItemStack packed = be.getItem(0).copy();
        CargoShipEntity back = Logistics.CARGO_SHIP.value().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (back != null) VehicleItem.restore(packed, back);
        garageResult = "shipsNear=" + ships.size() + " parked='" + parked + "' item=" + packed.getItem()
                + " shipGone=" + (ships.isEmpty() ? "?" : String.valueOf(ships.get(0).isRemoved()))
                + " holdBefore=" + holdBefore + " restoredHold=" + (back == null ? "null" : back.getItem(0) + "," + back.getItem(1)) + " fuel=" + GarageBlockEntity.fuelOf(packed)
                + " tag=" + packed.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY)
                        .copyTag().getCompound(GarageBlockEntity.VEHICLE_KEY).map(t -> t.keySet() + " items=" + t.get("Items")).orElse("none");
    }

    private static String blastResult = "";

    private static BlockPos defenseRow() {
        return base.offset(0, 0, -16);
    }

    private static void setUpDefense(ServerLevel level) {
        BlockPos row = defenseRow();
        BlockState stone = Blocks.STONE.defaultBlockState();
        // Turret on a stone floor, its generator beside it.
        box(level, row.offset(-2, -1, -3), row.offset(10, -1, 3), stone);
        level.setBlockAndUpdate(row, Defense.TURRET.value().defaultBlockState());
        level.setBlockAndUpdate(row.west(), FactoryCraft.GENERATOR.value().defaultBlockState());
        if (level.getBlockEntity(row.west()) instanceof Energy.Source generator) generator.setStored(100_000);
        // A second turret loaded with flint shot.
        BlockPos flint = row.offset(0, 0, 40);
        box(level, flint.offset(-2, -1, -3), flint.offset(10, -1, 3), stone);
        level.setBlockAndUpdate(flint, Defense.TURRET.value().defaultBlockState());
        level.setBlockAndUpdate(flint.west(), FactoryCraft.GENERATOR.value().defaultBlockState());
        if (level.getBlockEntity(flint.west()) instanceof Energy.Source generator) generator.setStored(100_000);
        if (level.getBlockEntity(flint) instanceof TurretBlockEntity turret) turret.setItem(0, new ItemStack(Flintwork.FLINT_SHOT.value(), 64));
        // Alarm with a caged husk next to it.
        BlockPos alarm = row.offset(60, 0, 0);
        box(level, alarm.offset(-1, -1, -1), alarm.offset(5, -1, 1), stone);
        level.setBlockAndUpdate(alarm, Defense.ALARM.value().defaultBlockState());
        box(level, alarm.offset(3, 0, -1), alarm.offset(5, 2, 1), Blocks.GLASS.defaultBlockState());
        box(level, alarm.offset(4, 0, 0), alarm.offset(4, 1, 0), Blocks.AIR.defaultBlockState());
        // Shutter: two controllers 5 above a floor, a redstone block beside the first.
        BlockPos shutter = row.offset(100, 5, 0);
        box(level, shutter.offset(-1, -6, -1), shutter.offset(2, -6, 1), stone);
        level.setBlockAndUpdate(shutter, Defense.SHUTTER.value().defaultBlockState());
        level.setBlockAndUpdate(shutter.east(), Defense.SHUTTER.value().defaultBlockState());
        level.setBlockAndUpdate(shutter.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        // Lift pads 10 apart.
        BlockPos pad = row.offset(120, 0, 0);
        level.setBlockAndUpdate(pad, Defense.LIFT_PAD.value().defaultBlockState());
        level.setBlockAndUpdate(pad.above(10), Defense.LIFT_PAD.value().defaultBlockState());
        // TNT-sized blast between stone, reinforced concrete and armour plating.
        BlockPos blast = row.offset(140, 0, 0);
        level.setBlockAndUpdate(blast.west(), Defense.REINFORCED_CONCRETE.value().defaultBlockState());
        level.setBlockAndUpdate(blast.east(), stone);
        level.setBlockAndUpdate(blast.north(), Defense.ARMOR_PLATING.value().defaultBlockState());
        level.explode(null, blast.getX() + 0.5, blast.getY() + 0.5, blast.getZ() + 0.5, 4.0F, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        blastResult = "concrete=" + level.getBlockState(blast.west()).is(Defense.REINFORCED_CONCRETE.value())
                + " plating=" + level.getBlockState(blast.north()).is(Defense.ARMOR_PLATING.value())
                + " stone=" + level.getBlockState(blast.east()).is(Blocks.STONE);
    }

    private static net.minecraft.world.entity.@org.jspecify.annotations.Nullable Entity husk(ServerLevel level, double x, double y, double z) {
        var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("husk"));
        var husk = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (husk == null) return null;
        husk.setPos(x, y, z);
        if (husk instanceof net.minecraft.world.entity.Mob mob) mob.setPersistenceRequired();
        level.addFreshEntity(husk);
        return husk;
    }

    private static net.minecraft.world.entity.@org.jspecify.annotations.Nullable Entity turretTarget;

    private static void defenseMobs(ServerLevel level) {
        BlockPos row = defenseRow();
        turretTarget = husk(level, row.getX() + 7.5, row.getY(), row.getZ() + 0.5);
        husk(level, row.getX() + 64.5, row.getY(), row.getZ() + 0.5);
        flintTarget = husk(level, row.getX() + 7.5, row.getY(), row.getZ() + 40.5);
    }

    private static net.minecraft.world.entity.@org.jspecify.annotations.Nullable Entity flintTarget;

    /** Flint: crusher to silica, silica recipes, sharpening in the forge, turret ammunition. */
    private static void logFlint(ServerLevel level) {
        StringBuilder out = new StringBuilder();
        try {
            ItemStack crushed = CrusherRecipes.resultFor(new ItemStack(Items.FLINT));
            out.append("crusher=").append(crushed);
            long alloys = AlloySmelterBlockEntity.RECIPES.stream().filter(r -> r.a().test(new ItemStack(Flintwork.SILICA_DUST.value()))
                    || r.b().test(new ItemStack(Flintwork.SILICA_DUST.value()))).count();
            out.append(" silicaAlloys=").append(alloys);
            var input = new net.minecraft.world.item.crafting.SingleRecipeInput(new ItemStack(Flintwork.SILICA_DUST.value()));
            out.append(" glass=").append(level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING, input, level)
                    .map(r -> r.value().assemble(input).getItem() == Items.GLASS).orElse(false));
            int recipes = 0;
            for (String id : new String[] {"flint_abrasive", "flint_shot", "silica_dust_to_glass", "silica_dust_to_glass_blasting"}) {
                var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath(FactoryCraft.MOD_ID, id));
                if (level.getServer().getRecipeManager().byKey(key).isPresent()) recipes++;
            }
            out.append(" recipes=").append(recipes).append("/4");
            // Sharpening: an enchanted iron pickaxe worn down to 50 uses left.
            var forge = new ToolForgeBlockEntity(BlockPos.ZERO, FactoryCraft.TOOL_FORGE.value().defaultBlockState());
            ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
            pick.enchant(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                    .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY), 3);
            pick.setDamageValue(pick.getMaxDamage() - 50);
            forge.setItem(0, pick);
            forge.setItem(2, new ItemStack(Flintwork.FLINT_ABRASIVE.value(), 2));
            var op = forge.find(level);
            ItemStack sharp = op == null ? ItemStack.EMPTY : op.maxOutputs().get(0);
            out.append(" sharpen=").append(pick.getMaxDamage() - pick.getDamageValue()).append("->")
                    .append(sharp.isEmpty() ? -1 : sharp.getMaxDamage() - sharp.getDamageValue())
                    .append('/').append(pick.getMaxDamage())
                    .append(" keepsEnchant=").append(!sharp.isEmpty() && sharp.isEnchanted())
                    .append(" consumes=").append(op == null ? "-" : java.util.Arrays.toString(op.consume()));
            pick.setDamageValue(0);
            out.append(" newToolRejected=").append(!forge.canPlaceItem(0, pick));
            // The loaded turret.
            BlockPos flint = defenseRow().offset(0, 0, 40);
            if (level.getBlockEntity(flint) instanceof TurretBlockEntity turret) {
                out.append(" turretShots=").append(turret.shots).append(" ammoLeft=").append(turret.ammo())
                        .append(" acceptsStone=").append(turret.canPlaceItem(0, new ItemStack(Items.STONE)));
            }
            out.append(" targetDead=").append(flintTarget == null ? "null" : String.valueOf(!flintTarget.isAlive()));
        } catch (RuntimeException e) {
            out.append(" error=").append(e);
        }
        com.mojang.logging.LogUtils.getLogger().info("FLINTTEST {}", out);
    }

    private static void logDefense(ServerLevel level) {
        BlockPos row = defenseRow();
        int shots = level.getBlockEntity(row) instanceof TurretBlockEntity t ? t.shots : -1;
        BlockPos alarm = row.offset(60, 0, 0);
        BlockPos shutter = row.offset(100, 5, 0);
        int depthA = level.getBlockEntity(shutter) instanceof ShutterControllerBlockEntity a ? a.depth(level) : -1;
        int depthB = level.getBlockEntity(shutter.east()) instanceof ShutterControllerBlockEntity b ? b.depth(level) : -1;
        BlockPos pad = row.offset(120, 0, 0);
        com.mojang.logging.LogUtils.getLogger().info(
                "DEFENSETEST turretShots={} targetDead={} alarmOn={} alarmSignal={} shutterDepth={}/{} liftUp={} liftDown={} blast[{}]",
                shots, turretTarget == null ? "null" : String.valueOf(!turretTarget.isAlive()),
                level.getBlockState(alarm).getValue(MachineBlock.LIT), level.hasNeighborSignal(alarm.north()),
                depthA, depthB, LiftPadBlock.next(level, pad, true), LiftPadBlock.next(level, pad.above(10), false), blastResult);
    }

    private static String economyResult = "";

    private static BlockPos envRow() {
        return base.offset(160, 0, 16);
    }

    private static void setUpEnvironment(ServerLevel level) {
        BlockPos row = envRow();
        // Air: a dirty chunk, and another with a running air purifier.
        AirQuality.add(level, row, 500);
        BlockPos purified = row.offset(48, 0, 0);
        AirQuality.add(level, purified, 300);
        powered(level, purified, FactoryCraft.AIR_PURIFIER.value());
        // Recycler with iron pickaxes and oak stairs.
        BlockPos recycler = row.offset(16, 0, 0);
        powered(level, recycler, Economy.RECYCLER.value());
        if (level.getBlockEntity(recycler) instanceof RecyclerBlockEntity be) be.setItem(0, new ItemStack(Items.IRON_PICKAXE, 1));
        BlockPos recycler2 = row.offset(20, 0, 0);
        powered(level, recycler2, Economy.RECYCLER.value());
        if (level.getBlockEntity(recycler2) instanceof RecyclerBlockEntity be) be.setItem(0, new ItemStack(Items.OAK_STAIRS, 8));
        // Shop, contracts and zone, with a stand-in player.
        var buyer = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        BlockPos shop = row.offset(28, 0, 0);
        level.setBlockAndUpdate(shop, Economy.VENDING_MACHINE.value().defaultBlockState());
        String sale = "none";
        if (level.getBlockEntity(shop) instanceof VendingMachineBlockEntity vending) {
            vending.setOwner(java.util.UUID.randomUUID());
            vending.setItem(VendingMachineBlockEntity.PRICE, new ItemStack(Items.EMERALD, 1));
            vending.setItem(VendingMachineBlockEntity.GOODS, new ItemStack(Items.BREAD, 2));
            vending.setItem(2, new ItemStack(Items.BREAD, 10));
            buyer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD, 3));
            vending.buy(buyer, net.minecraft.world.InteractionHand.MAIN_HAND);
            String second = vending.buy(buyer, net.minecraft.world.InteractionHand.MAIN_HAND).getString();
            sale = "stock=" + vending.stock() + " paid=" + vending.getItem(ProcessingMenu.BIG_INPUTS) + " emeraldsLeft="
                    + buyer.getMainHandItem().getCount() + " msg='" + second + "'";
        }
        BlockPos board = row.offset(32, 0, 0);
        level.setBlockAndUpdate(board, Economy.CONTRACT_BOARD.value().defaultBlockState());
        String contract = "none";
        if (level.getBlockEntity(board) instanceof ContractBoardBlockEntity be) {
            be.work(level);
            var first = be.contracts().get(0);
            buyer.getInventory().clearContent();
            buyer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(first.item, first.wanted));
            be.deliver(buyer, net.minecraft.world.InteractionHand.MAIN_HAND);
            contract = "posted=" + be.contracts().size() + " want=" + first.wanted + "x" + first.item + " done=" + first.done()
                    + " reward=" + first.reward;
        }
        BlockPos zone = row.offset(36, 0, 0);
        level.setBlockAndUpdate(zone, Economy.ZONE_CONTROLLER.value().defaultBlockState());
        String zoneResult = "none";
        if (level.getBlockEntity(zone) instanceof ZoneControllerBlockEntity be) {
            be.setOwner(java.util.UUID.randomUUID());
            be.work(level);
            boolean strangerInside = ZoneControllerBlockEntity.allowed(level, zone.offset(3, 0, 3), buyer);
            boolean strangerOutside = ZoneControllerBlockEntity.allowed(level, zone.offset(40, 0, 0), buyer);
            ItemStack card = new ItemStack(Economy.ACCESS_CARD.value());
            be.bind(buyer, card);
            buyer.getInventory().add(card);
            boolean withCard = ZoneControllerBlockEntity.allowed(level, zone.offset(3, 0, 3), buyer);
            level.setBlockAndUpdate(zone.offset(2, 0, 0), Blocks.STONE.defaultBlockState());
            level.explode(null, zone.getX() + 2.5, zone.getY() + 1.5, zone.getZ() + 0.5, 3.0F, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
            zoneResult = "strangerInside=" + strangerInside + " outside=" + strangerOutside + " withCard=" + withCard
                    + " stoneSurvivesTnt=" + level.getBlockState(zone.offset(2, 0, 0)).is(Blocks.STONE);
        }
        economyResult = "shop[" + sale + "] contract[" + contract + "] zone[" + zoneResult + "]";
    }

    private static void logEnvironment(ServerLevel level) {
        BlockPos row = envRow();
        StatsPayload stats = ProductionStats.snapshot(level, 5);
        com.mojang.logging.LogUtils.getLogger().info(
                "ENVTEST air={} felt={} purifiedChunk={} recyclerPick=[{}] recyclerStairs=[{}] statsItems={} top={} {}",
                AirQuality.get(level, row), AirQuality.felt(level, row), AirQuality.get(level, row.offset(48, 0, 0)),
                outputs(level, row.offset(16, 0, 0)), outputs(level, row.offset(20, 0, 0)),
                stats.lines().size(), stats.lines().isEmpty() ? "none" : stats.lines().get(0).stack() + "=" + stats.lines().get(0).sum(),
                economyResult);
    }

    private static String teleportResult = "";
    private static String launchResult = "";

    private static BlockPos endRow() {
        return base.offset(160, 0, -16);
    }

    private static void setUpEndgame(ServerLevel level) {
        BlockPos row = endRow();
        // Accelerator with 24 magnets, coal blocks in.
        powered(level, row, Endgame.ACCELERATOR.value());
        box(level, row.offset(1, 0, 0), row.offset(8, 0, 3), Endgame.MAGNET.value().defaultBlockState());
        if (level.getBlockEntity(row) instanceof AcceleratorBlockEntity be) be.setItem(0, new ItemStack(Items.COAL_BLOCK, 1));
        // Antimatter reactor with one cell.
        BlockPos reactor = row.offset(20, 0, 0);
        level.setBlockAndUpdate(reactor, Endgame.ANTIMATTER_REACTOR.value().defaultBlockState());
        if (level.getBlockEntity(reactor) instanceof AntimatterReactorBlockEntity be) be.setItem(0, new ItemStack(Endgame.ANTIMATTER_CELL.value()));
        // Teleporters 20 apart.
        BlockPos padA = row.offset(30, 0, 0);
        BlockPos padB = row.offset(50, 0, 0);
        powered(level, padA, Endgame.TELEPORTER.value());
        level.setBlockAndUpdate(padB, Endgame.TELEPORTER.value().defaultBlockState());
        if (level.getBlockEntity(padA) instanceof TeleporterBlockEntity a && level.getBlockEntity(padB) instanceof TeleporterBlockEntity b) {
            a.link(padB, level.dimension());
            b.link(padA, level.dimension());
        }
        // Launch pad, loaded, and an orbital receiver.
        BlockPos pad = row.offset(70, 0, 0);
        level.setBlockAndUpdate(pad, Endgame.LAUNCH_PAD.value().defaultBlockState());
        level.setBlockAndUpdate(pad.west(), FactoryCraft.GENERATOR.value().defaultBlockState());
        if (level.getBlockEntity(pad.west()) instanceof Energy.Source generator) generator.setStored(100_000);
        if (level.getBlockEntity(pad) instanceof LaunchPadBlockEntity be) {
            be.setItem(0, new ItemStack(Endgame.ROCKET.value()));
            be.setItem(1, new ItemStack(Endgame.SOLAR_SATELLITE.value()));
            be.setItem(2, new ItemStack(Endgame.ROCKET_FUEL.value(), 8));
            launchResult = "start='" + be.start(level).getString() + "' solarBefore=" + Orbit.get(level).solar();
        }
        level.setBlockAndUpdate(row.offset(80, 0, 0), Endgame.ORBITAL_RECEIVER.value().defaultBlockState());
    }

    private static void teleportTest(ServerLevel level) {
        BlockPos padA = endRow().offset(30, 0, 0);
        var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("armor_stand"));
        var stand = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (stand == null || !(level.getBlockEntity(padA) instanceof TeleporterBlockEntity pad)) return;
        stand.setPos(padA.getX() + 0.5, padA.getY() + 1, padA.getZ() + 0.5);
        level.addFreshEntity(stand);
        String msg = pad.teleport(stand).getString();
        teleportResult = "msg='" + msg + "' standX=" + Math.round(stand.getX() - endRow().getX());
    }

    private static void logEndgame(ServerLevel level) {
        BlockPos row = endRow();
        int magnets = level.getBlockEntity(row) instanceof AcceleratorBlockEntity a ? a.magnets() : -1;
        String accel = level.getBlockEntity(row) instanceof AcceleratorBlockEntity a
                ? "time=" + a.time() + " net=" + a.energyLink().stored(level) + " find=" + (a.find(level) != null) + " lit=" + level.getBlockState(row).getValue(MachineBlock.LIT) : "none";
        String reactor = level.getBlockEntity(row.offset(20, 0, 0)) instanceof AntimatterReactorBlockEntity r
                ? "stored=" + r.stored() + " rate=" + r.rate() + " burn=" + r.burn() : "none";
        int receiver = level.getBlockEntity(row.offset(80, 0, 0)) instanceof Energy.Source s ? s.rate() : -1;
        int rockets = level.getEntitiesOfClass(RocketEntity.class, new net.minecraft.world.phys.AABB(row.offset(60, -10, -10).getX(), level.getMinY(),
                row.getZ() - 10, row.getX() + 80, level.getMaxY() + 100, row.getZ() + 10)).size();
        Orbit orbit = Orbit.get(level);
        com.mojang.logging.LogUtils.getLogger().info(
                "ENDGAMETEST magnets={} accel[{}] accelerator=[{}] reactor[{}] teleport[{}] launch[{}] rocketsFlying={} orbit={}/{} receiverRate={}",
                magnets, accel, outputs(level, row), reactor, teleportResult, launchResult, rockets, orbit.solar(), orbit.survey(), receiver);
    }

    private static String researchBefore = "";

    private static void setUpResearch(ServerLevel level) {
        BlockPos station = base.offset(260, 0, -16);
        powered(level, station, ResearchBlocks.STATION.value());
        if (level.getBlockEntity(station) instanceof ResearchStationBlockEntity be) {
            be.setItem(0, new ItemStack(Materials.CIRCUIT.value(), 3));
            be.setItem(1, new ItemStack(Materials.ADVANCED_CIRCUIT.value(), 2));
        }
        researchBefore = "points=" + Research.state(level).points() + " turretLocked=" + (Research.lockOf(level, new ItemStack(Defense.TURRET_ITEM.value())) != null)
                + " generatorLocked=" + (Research.lockOf(level, new ItemStack(FactoryCraft.GENERATOR.value())) != null);
    }

    /** Installs modules the three ways a player can: right-click, shift-click in the screen, and drag into a slot. */
    private static void logModules(ServerLevel level, BlockPos base) {
        StringBuilder out = new StringBuilder();
        try {
            var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
            BlockPos at = base.offset(0, 2, -40);
            player.setPos(at.getX(), at.getY(), at.getZ());
            net.minecraft.world.InteractionHand hand = net.minecraft.world.InteractionHand.MAIN_HAND;

            DumpTruckEntity truck = FactoryCraft.DUMP_TRUCK.value().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            truck.setPos(at.getX() + 3, at.getY(), at.getZ());
            level.addFreshEntity(truck);
            player.setItemInHand(hand, new ItemStack(FactoryCraft.UPGRADE_ITEMS.get(Upgrade.TURBO).value(), 2));
            var r = truck.interact(player, hand, truck.position());
            out.append("rightClick=").append(r).append(" turbo=").append(VehicleEngine.of(truck).has(Upgrade.TURBO))
                    .append(" handLeft=").append(player.getMainHandItem().getCount());

            ExcavatorEntity digger = FactoryCraft.EXCAVATOR.value().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            digger.setPos(at.getX() - 6, at.getY(), at.getZ());
            level.addFreshEntity(digger);
            VehicleEngine engine = VehicleEngine.of(digger);
            player.getInventory().clearContent();
            player.getInventory().setItem(9, new ItemStack(FactoryCraft.UPGRADE_ITEMS.get(Upgrade.EFFICIENT_ENGINE).value(), 1));
            VehicleMenu menu = new VehicleMenu(1, player.getInventory(), new net.minecraft.world.SimpleContainer(0), engine.modules(), 0, digger);
            int playerSlot = -1;
            for (int i = 0; i < menu.slots.size(); i++) {
                if (menu.slots.get(i).container == player.getInventory() && menu.slots.get(i).getContainerSlot() == 9) playerSlot = i;
            }
            menu.quickMoveStack(player, playerSlot);
            out.append(" shiftClick=").append(engine.has(Upgrade.EFFICIENT_ENGINE));

            ItemStack carried = menu.slots.get(1).safeInsert(new ItemStack(FactoryCraft.UPGRADE_ITEMS.get(Upgrade.BIG_TANK).value(), 1));
            out.append(" drag=").append(engine.has(Upgrade.BIG_TANK)).append(" carriedLeft=").append(carried.getCount())
                    .append(" mayPlace=").append(menu.slots.get(2).mayPlace(new ItemStack(FactoryCraft.UPGRADE_ITEMS.get(Upgrade.ORE_FILTER).value())));
            truck.discard();
            digger.discard();
        } catch (RuntimeException e) {
            out.append(" error=").append(e);
        }
        com.mojang.logging.LogUtils.getLogger().info("MODULETEST {}", out);
    }

    /** Datapack machine recipes: add one, replace one, remove one, then go back to the built-ins. */
    private static void logMachineRecipes() {
        java.util.function.Function<String, com.google.gson.JsonObject> json = text -> com.google.gson.JsonParser.parseString(text).getAsJsonObject();
        MachineRecipes.apply(java.util.List.of(
                json.apply("{\"type\":\"press\",\"input\":\"minecraft:dirt\",\"input_count\":2,\"result\":\"minecraft:coarse_dirt\",\"count\":3}"),
                json.apply("{\"type\":\"crusher\",\"input\":\"#minecraft:logs\",\"result\":\"minecraft:stick\",\"count\":6}"),
                json.apply("{\"type\":\"remove\",\"machine\":\"press\",\"input\":\"minecraft:coal\"}"),
                json.apply("{\"type\":\"alloy_smelter\",\"input_a\":\"minecraft:sand\",\"count_a\":2,\"input_b\":\"#c:ingots/iron\",\"count_b\":1,\"result\":\"minecraft:glass\",\"count\":5}"),
                json.apply("{\"type\":\"bogus\"}")));
        boolean dirt = PressBlockEntity.RECIPES.stream().anyMatch(r -> r.input().get() == Items.DIRT && r.outCount() == 3);
        boolean coalGone = PressBlockEntity.RECIPES.stream().noneMatch(r -> r.input().get() == Items.COAL);
        ItemStack logs = CrusherRecipes.resultFor(new ItemStack(Items.OAK_LOG));
        boolean alloy = AlloySmelterBlockEntity.RECIPES.stream().anyMatch(r -> r.output().get() == Items.GLASS);
        int loaded = MachineRecipes.loaded;
        MachineRecipes.apply(java.util.List.of());
        boolean restored = PressBlockEntity.RECIPES.size() == PressBlockEntity.DEFAULTS.size()
                && CrusherRecipes.ENTRIES.size() == CrusherRecipes.DEFAULTS.size();
        com.mojang.logging.LogUtils.getLogger().info("RECIPETEST loaded={} pressAdded={} coalRemoved={} crusherTag={} alloyAdded={} restored={} pressDefaults={}",
                loaded, dirt, coalGone, logs, alloy, restored, PressBlockEntity.DEFAULTS.size());
    }

    /** Assembler: a planks pattern makes a crafting table; next to a terminal it pulls requested ingredients and stores results. */
    private static void logAssembler(ServerLevel level, BlockPos base) {
        StringBuilder out = new StringBuilder();
        try {
            BlockPos at = base.offset(6, 1, -40);
            BlockPos terminal = at.east();
            BlockPos chest = terminal.east();
            level.setBlock(at, Automation.ASSEMBLER.value().defaultBlockState(), 3);
            level.setBlock(terminal, Logistics.STORAGE_TERMINAL.value().defaultBlockState(), 3);
            level.setBlock(chest, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
            AssemblerBlockEntity assembler = (AssemblerBlockEntity) level.getBlockEntity(at);
            var box = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(chest);
            box.setItem(0, new ItemStack(Items.OAK_PLANKS, 20));
            for (int slot : new int[] {0, 1, 3, 4}) assembler.setPattern(slot, new ItemStack(Items.OAK_PLANKS));
            out.append("result=").append(assembler.result(level));
            out.append(" findEmpty=").append(assembler.find(level) != null);
            var network = StorageNetwork.scan(level, terminal);
            out.append(" onNetwork=").append(network.assemblers().size());
            assembler.request(2);
            assembler.serveNetwork(level);
            out.append(" buffer=").append(assembler.getItem(0));
            var op = assembler.find(level);
            out.append(" find=").append(op == null ? "null" : op.maxOutputs());
            assembler.setItem(AssemblerBlockEntity.BUFFER, new ItemStack(Items.CRAFTING_TABLE));
            assembler.serveNetwork(level);
            out.append(" pushed=").append(StorageNetwork.scan(level, terminal).count(
                    net.neoforged.neoforge.transfer.item.ItemResource.of(new ItemStack(Items.CRAFTING_TABLE))));
            out.append(" chestPlanks=").append(box.getItem(0).getCount());
            assembler.setPattern(0, new ItemStack(Items.DIRT));
            out.append(" badPattern=").append(assembler.result(level).isEmpty());
        } catch (RuntimeException e) {
            out.append(" error=").append(e);
        }
        com.mojang.logging.LogUtils.getLogger().info("ASSEMBLERTEST {}", out);
    }

    /** Import bus empties a chest into the network; export bus stocks another chest with coal from it. */
    private static void logBuses(ServerLevel level, BlockPos base) {
        StringBuilder out = new StringBuilder();
        try {
            BlockPos a = base.offset(14, 1, -40);
            BlockPos importer = a.east();
            BlockPos terminal = importer.east();
            BlockPos storage = terminal.east();
            BlockPos exporter = terminal.above();
            BlockPos c = exporter.above();
            var chest = net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState();
            level.setBlock(a, chest, 3);
            level.setBlock(storage, chest, 3);
            level.setBlock(c, chest, 3);
            level.setBlock(terminal, Logistics.STORAGE_TERMINAL.value().defaultBlockState(), 3);
            level.setBlock(importer, Automation.IMPORT_BUS.value().defaultBlockState().setValue(BusBlock.FACING, Direction.WEST), 3);
            level.setBlock(exporter, Automation.EXPORT_BUS.value().defaultBlockState().setValue(BusBlock.FACING, Direction.UP), 3);
            var boxA = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(a);
            var boxB = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(storage);
            var boxC = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(c);
            boxA.setItem(0, new ItemStack(Items.IRON_INGOT, 20));
            boxB.setItem(5, new ItemStack(Items.COAL, 10));
            BusBlockEntity in = (BusBlockEntity) level.getBlockEntity(importer);
            BusBlockEntity outBus = (BusBlockEntity) level.getBlockEntity(exporter);
            out.append("import1=").append(in.move(level)).append(" import2=").append(in.move(level));
            out.append(" chestA=").append(boxA.getItem(0).getCount()).append(" network=").append(boxB.countItem(Items.IRON_INGOT));
            out.append(" exportNoFilter=").append(outBus.move(level));
            outBus.setFilter(0, new ItemStack(Items.COAL));
            out.append(" export=").append(outBus.move(level)).append(" chestC=").append(boxC.countItem(Items.COAL))
                    .append(" coalLeft=").append(boxB.countItem(Items.COAL));
            in.setFilter(0, new ItemStack(Items.GOLD_INGOT));
            boxA.setItem(1, new ItemStack(Items.IRON_INGOT, 5));
            out.append(" filtered=").append(in.move(level));
        } catch (RuntimeException e) {
            out.append(" error=").append(e);
        }
        com.mojang.logging.LogUtils.getLogger().info("BUSTEST {}", out);
    }

    /** Machine faces: output face pushes into a chest on the side, an input-only face refuses extraction, a closed face shows no slots. */
    private static void logSides(ServerLevel level, BlockPos base) {
        StringBuilder out = new StringBuilder();
        try {
            BlockPos at = base.offset(20, 1, -40);
            level.setBlock(at, FactoryCraft.CRUSHER.value().defaultBlockState(), 3);
            level.setBlock(at.east(), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
            MachineBlockEntity crusher = (MachineBlockEntity) level.getBlockEntity(at);
            int out0 = -1;
            for (int i = 0; i < crusher.getContainerSize(); i++) if (crusher.isOutputSlot(i)) { out0 = i; break; }
            crusher.setItem(out0, new ItemStack(Items.GRAVEL, 8));
            out.append("east=").append(crusher.cycleSide(Direction.EAST)).append(",").append(crusher.cycleSide(Direction.EAST));
            crusher.pushOutputs(level, at, level.getBlockState(at));
            var box = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(at.east());
            out.append(" chest=").append(box.countItem(Items.GRAVEL));
            crusher.cycleSide(Direction.UP);
            out.append(" upTake=").append(crusher.canTakeItemThroughFace(out0, crusher.getItem(out0), Direction.UP));
            out.append(" eastPlace=").append(crusher.canPlaceItemThroughFace(0, new ItemStack(Items.RAW_IRON), Direction.EAST));
            crusher.cycleSide(Direction.DOWN); crusher.cycleSide(Direction.DOWN); crusher.cycleSide(Direction.DOWN);
            out.append(" downSlots=").append(crusher.getSlotsForFace(Direction.DOWN).length);
            out.append(" northSlots=").append(crusher.getSlotsForFace(Direction.NORTH).length);
        } catch (RuntimeException e) {
            out.append(" error=").append(e);
        }
        com.mojang.logging.LogUtils.getLogger().info("SIDETEST {}", out);
    }

    /** Piped fuels: diesel down a pipe into a tank, crude into a refinery, diesel into a generator that burns it. */
    private static void logFuels(ServerLevel level, BlockPos base) {
        StringBuilder out = new StringBuilder();
        try {
            BlockPos refinery = base.offset(26, 1, -40);
            BlockPos pipe = refinery.east();
            BlockPos tank = pipe.east();
            BlockPos generator = refinery.west();
            level.setBlock(refinery, FactoryCraft.REFINERY.value().defaultBlockState(), 3);
            level.setBlock(pipe, FactoryCraft.FLUID_PIPE.value().defaultBlockState(), 3);
            level.setBlock(tank, FactoryCraft.FLUID_TANK.value().defaultBlockState(), 3);
            level.setBlock(generator.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            out.append("delivered=").append(FluidPipes.deliver(level, refinery, Fuels.DIESEL.value(), FluidStorage.BUCKET));
            FluidTankBlockEntity box = (FluidTankBlockEntity) level.getBlockEntity(tank);
            out.append(" tank=").append(box.fluids().amount(0)).append(" ").append(box.fluids().describe(0).getString());
            RefineryBlockEntity ref = (RefineryBlockEntity) level.getBlockEntity(refinery);
            out.append(" crudeIn=").append(FluidStorage.offer(level, refinery, Direction.EAST, Fuels.CRUDE_OIL.value(), FluidStorage.BUCKET));
            out.append(" dieselRefused=").append(!FluidStorage.offer(level, refinery, Direction.EAST, Fuels.DIESEL.value(), FluidStorage.BUCKET));
            out.append(" refineryFinds=").append(ref.find(level) != null);
            level.setBlock(generator, FactoryCraft.GENERATOR.value().defaultBlockState(), 3);
            out.append(" genIn=").append(FluidStorage.offer(level, generator, Direction.UP, Fuels.DIESEL.value(), 2 * FluidStorage.BUCKET));
            GeneratorBlockEntity gen = (GeneratorBlockEntity) level.getBlockEntity(generator);
            MachineBlockEntity.serverTick(level, generator, level.getBlockState(generator), gen);
            out.append(" genLeft=").append(gen.fluids().amount(0)).append(" burning=").append(level.getBlockState(generator).getValue(MachineBlock.LIT));
            out.append(" crudeName=").append(FluidStorage.fluidName(Fuels.CRUDE_OIL.value()).getString());
        } catch (RuntimeException e) {
            out.append(" error=").append(e);
        }
        com.mojang.logging.LogUtils.getLogger().info("FUELTEST {}", out);
    }

    /** Oil fields: deep layer at least as rich as the surface, worldgen features registered, detector works. */
    private static void logOilFields(ServerLevel level, BlockPos base) {
        StringBuilder out = new StringBuilder();
        try {
            int surface = 0, deep = 0, deeperOrEqual = 0, ocean = 0, oceanChunks = 0;
            for (int i = 0; i < 200; i++) {
                net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(i * 7 - 700, i * 3 - 300);
                int s1 = OilDeposits.richness(level, chunk, 64);
                int s2 = OilDeposits.richness(level, chunk, -32);
                if (s1 > 0) surface++;
                if (s2 > 0) deep++;
                if (s2 >= s1) deeperOrEqual++;
            }
            out.append("surfaceWithOil=").append(surface).append("/200 deepWithOil=").append(deep).append("/200 deepNotWorse=").append(deeperOrEqual);
            var features = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.PLACED_FEATURE);
            out.append(" shaleFeature=").append(features.get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.PLACED_FEATURE,
                    net.minecraft.resources.Identifier.fromNamespaceAndPath(FactoryCraft.MOD_ID, "oil_shale"))).isPresent());
            out.append(" tarFeature=").append(features.get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.PLACED_FEATURE,
                    net.minecraft.resources.Identifier.fromNamespaceAndPath(FactoryCraft.MOD_ID, "tar_sand"))).isPresent());
            var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
            player.setPos(base.getX(), base.getY() + 2, base.getZ());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(OilFields.OIL_DETECTOR.value()));
            out.append(" detector=").append(OilFields.OIL_DETECTOR.value().use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND));
        } catch (RuntimeException e) {
            out.append(" error=").append(e);
        }
        com.mojang.logging.LogUtils.getLogger().info("OILTEST {}", out);
    }

    /** Chemical bath: raw iron x4, iron ore x8, needs sulfur and water, refuses dirt. */
    private static void logChemicalBath(ServerLevel level, BlockPos base) {
        StringBuilder out = new StringBuilder();
        try {
            BlockPos at = base.offset(32, 1, -40);
            level.setBlock(at, Processing.CHEMICAL_BATH.value().defaultBlockState(), 3);
            ChemicalBathBlockEntity bath = (ChemicalBathBlockEntity) level.getBlockEntity(at);
            bath.setItem(0, new ItemStack(Items.RAW_IRON, 4));
            out.append("noSulfur=").append(bath.find(level) == null);
            bath.setItem(1, new ItemStack(Exotic.SULFUR.value(), 4));
            out.append(" noWater=").append(bath.find(level) == null);
            out.append(" waterIn=").append(FluidStorage.offer(level, at, Direction.UP, net.minecraft.world.level.material.Fluids.WATER, FluidStorage.BUCKET));
            var op = bath.find(level);
            out.append(" raw=").append(op == null ? "null" : op.maxOutputs());
            out.append(" ore=").append(ChemicalBathBlockEntity.result(new ItemStack(Items.IRON_ORE)));
            out.append(" tin=").append(ChemicalBathBlockEntity.result(new ItemStack(Materials.TIN.raw().value())));
            out.append(" dirt=").append(ChemicalBathBlockEntity.result(new ItemStack(Items.DIRT)));
            out.append(" acceptsDirt=").append(bath.canPlaceItem(0, new ItemStack(Items.DIRT)));
        } catch (RuntimeException e) {
            out.append(" error=").append(e);
        }
        com.mojang.logging.LogUtils.getLogger().info("BATHTEST {}", out);
    }

    /** Tank gauge: half a tank of diesel shows fill 4 and the diesel colour. */
    private static void logTankGauge(ServerLevel level, BlockPos base) {
        StringBuilder out = new StringBuilder();
        try {
            BlockPos at = base.offset(36, 1, -40);
            level.setBlock(at, FactoryCraft.FLUID_TANK.value().defaultBlockState(), 3);
            FluidStorage.offer(level, at, Direction.UP, Fuels.DIESEL.value(), FluidTankBlockEntity.CAPACITY / 2);
            FluidTankBlockEntity tank = (FluidTankBlockEntity) level.getBlockEntity(at);
            tank.showLevelForTest(level);
            var state = level.getBlockState(at);
            out.append("fill=").append(state.getValue(FluidTankBlock.FILL)).append(" content=").append(state.getValue(FluidTankBlock.CONTENT));
            int bathInputs = 0;
            for (net.minecraft.world.item.Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
                if (ChemicalBathBlockEntity.result(new ItemStack(item)) != null) bathInputs++;
            }
            out.append(" bathInputs=").append(bathInputs);
        } catch (RuntimeException e) {
            out.append(" error=").append(e);
        }
        com.mojang.logging.LogUtils.getLogger().info("TANKTEST {}", out);
    }

    /** Our mining tools take table enchantments (efficiency, fortune, unbreaking...). */
    private static void logEnchanting() {
        java.util.function.Function<String, net.minecraft.tags.TagKey<net.minecraft.world.item.Item>> tag = path ->
                net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.Identifier.withDefaultNamespace(path));
        StringBuilder out = new StringBuilder();
        for (var item : java.util.List.of(FactoryCraft.STONE_HAMMER, FactoryCraft.NETHERITE_DRILL, FactoryCraft.IRON_CHAINSAW,
                FactoryCraft.DIAMOND_EXCAVATING_SHOVEL, FactoryCraft.TITAN_HAMMER, FactoryCraft.MULTITOOL)) {
            ItemStack stack = new ItemStack(item.value());
            out.append(item.getId().getPath()).append("=").append(stack.isEnchantable()).append("/")
                    .append(stack.is(tag.apply("enchantable/mining"))).append("/").append(stack.is(tag.apply("enchantable/durability"))).append(" ");
        }
        com.mojang.logging.LogUtils.getLogger().info("ENCHANTTEST {}", out);
    }

    /** The FactoryCraft advancement tab loaded (a bad file would be skipped by the game). */
    private static void logAdvancements(ServerLevel level) {
        int loaded = 0;
        boolean root = false;
        for (var holder : level.getServer().getAdvancements().getAllAdvancements()) {
            if (!holder.id().getNamespace().equals(FactoryCraft.MOD_ID) || !holder.id().getPath().startsWith("factory/")) continue;
            loaded++;
            if (holder.id().getPath().equals("factory/root")) root = holder.value().display().isPresent();
        }
        com.mojang.logging.LogUtils.getLogger().info("ADVTEST loaded={} rootDisplayed={}", loaded, root);
    }

    /** Jade diagnostics: an empty press waits for materials, a wrong item is invalid, a right one has no power. */
    private static void logDiagnostics(ServerLevel level, BlockPos base) {
        StringBuilder out = new StringBuilder();
        try {
            BlockPos at = base.offset(40, 1, -40);
            level.setBlock(at, FactoryCraft.PRESS.value().defaultBlockState(), 3);
            PressBlockEntity press = (PressBlockEntity) level.getBlockEntity(at);
            out.append("empty=").append(diagnostic(level, at, press));
            press.setItem(0, new ItemStack(Items.DIRT));
            out.append(" wrong=").append(diagnostic(level, at, press));
            press.setItem(0, new ItemStack(Items.IRON_INGOT, 4));
            out.append(" unpowered=").append(diagnostic(level, at, press));
        } catch (RuntimeException e) {
            out.append(" error=").append(e);
        }
        com.mojang.logging.LogUtils.getLogger().info("DIAGTEST {}", out);
    }

    private static String diagnostic(ServerLevel level, BlockPos at, MachineBlockEntity machine) {
        MachineBlockEntity.serverTick(level, at, level.getBlockState(at), machine);
        java.util.List<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>();
        machine.jadeInfo(lines);
        String text = lines.toString();
        int i = text.indexOf("diagnostic.");
        if (i < 0) return "none";
        int end = i + 11;
        while (end < text.length() && (Character.isLetter(text.charAt(end)) || text.charAt(end) == '_')) end++;
        return text.substring(i + 11, end);
    }

    /** Furnace experience: kept while smelting, given to the player who takes the products; electric furnace on FE. */
    private static void logFurnaces(ServerLevel level, BlockPos base) {
        StringBuilder out = new StringBuilder();
        try {
            var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
            BlockPos at = base.offset(44, 1, -40);
            level.setBlock(at, FactoryCraft.INDUSTRIAL_FURNACE.value().defaultBlockState(), 3);
            IndustrialFurnaceBlockEntity furnace = (IndustrialFurnaceBlockEntity) level.getBlockEntity(at);
            furnace.setItem(0, new ItemStack(Items.RAW_IRON, 8));
            furnace.setItem(1, new ItemStack(Items.COAL, 2));
            for (int i = 0; i < 60; i++) MachineBlockEntity.serverTick(level, at, level.getBlockState(at), furnace);
            out.append("industrial=").append(furnace.getItem(2).getCount()).append('x').append(furnace.getItem(2).getItem())
                    .append(" xp=").append(String.format(java.util.Locale.ROOT, "%.1f", furnace.storedExperience()));
            out.append(" taken=").append(takeAndCountOrbs(level, player, at, furnace, 2));

            BlockPos at2 = base.offset(46, 1, -40);
            level.setBlock(at2, Processing.ELECTRIC_FURNACE.value().defaultBlockState(), 3);
            ElectricFurnaceBlockEntity electric = (ElectricFurnaceBlockEntity) level.getBlockEntity(at2);
            electric.setItem(0, new ItemStack(Items.RAW_GOLD, 20));
            out.append(" unpowered=").append(diagnostic(level, at2, electric));
            electric.energyLink().feInput().set(10_000);
            for (int i = 0; i < 25; i++) MachineBlockEntity.serverTick(level, at2, level.getBlockState(at2), electric);
            out.append(" electric=").append(electric.getItem(1).getCount()).append('x').append(electric.getItem(1).getItem())
                    .append(" left=").append(electric.getItem(0).getCount())
                    .append(" xp=").append(String.format(java.util.Locale.ROOT, "%.1f", electric.storedExperience()));
            out.append(" taken=").append(takeAndCountOrbs(level, player, at2, electric, 1));
            out.append(" dirtAccepted=").append(electric.canPlaceItem(0, new ItemStack(Items.DIRT)));
        } catch (RuntimeException e) {
            out.append(" error=").append(e);
        }
        com.mojang.logging.LogUtils.getLogger().info("FURNACETEST {}", out);
    }

    /** Takes the first output through the menu like a player would; returns the experience in the orbs that appear. */
    private static String takeAndCountOrbs(ServerLevel level, net.minecraft.world.entity.player.Player player, BlockPos at,
                                           MachineBlockEntity machine, int slotIndex) {
        player.setPos(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
        var menu = ((net.minecraft.world.MenuProvider) machine).createMenu(0, player.getInventory(), player);
        var slot = menu.getSlot(slotIndex);
        ItemStack taken = slot.remove(slot.getItem().getCount());
        slot.onTake(player, taken);
        var box = new net.minecraft.world.phys.AABB(at).inflate(4);
        int xp = 0;
        for (var orb : level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, box)) {
            xp += orb.getValue();
            orb.discard();
        }
        return taken.getCount() + "/orbsXp=" + xp + "/left=" + ((StoredExperience) machine).storedExperience();
    }

    /** Datapack forge materials: an untagged item added, a tag tuned, a material removed; auto colour from a texture. */
    private static void logToolMaterials(ServerLevel level) {
        StringBuilder out = new StringBuilder();
        try {
            java.util.List<com.google.gson.JsonObject> entries = new java.util.ArrayList<>();
            for (String json : new String[] {
                    "{\"item\": \"minecraft:prismarine_shard\", \"durability\": 777, \"tier\": 3, \"color\": \"#11AA33\", \"trait\": \"smelt\"}",
                    "{\"tag\": \"#c:gems/quartz\", \"durability\": 600}",
                    "{\"item\": \"minecraft:gold_ingot\", \"remove\": true}",
                    "{\"item\": \"othermod:ruby\", \"durability\": 5}"}) {
                entries.add(com.google.gson.JsonParser.parseString(json).getAsJsonObject());
            }
            ToolMaterials.apply(entries);
            ToolForge.Stats shard = ToolForge.statsFor(new ItemStack(Items.PRISMARINE_SHARD));
            ToolForge.Stats quartz = ToolForge.statsFor(new ItemStack(Items.QUARTZ));
            ToolForge.Stats gold = ToolForge.statsFor(new ItemStack(Items.GOLD_INGOT));
            ToolForge.Stats iron = ToolForge.statsFor(new ItemStack(Items.IRON_INGOT));
            out.append("loaded=").append(ToolMaterials.loaded)
                    .append(" shard=").append(shard == null ? "null" : shard.durability() + "/t" + shard.tier() + "/" + Integer.toHexString(shard.color()) + "/" + shard.trait())
                    .append(" quartz=").append(quartz == null ? "null" : quartz.durability() + "/t" + quartz.tier() + "/auto=" + (quartz.color() == ToolForge.AUTO_COLOR))
                    .append(" gold=").append(gold == null ? "removed" : "kept")
                    .append(" iron=").append(iron == null ? "null" : iron.durability());
            ItemStack hammer = ToolForge.forge(ToolForge.Kind.HAMMER, new ItemStack(Items.QUARTZ), quartz, level.registryAccess());
            out.append(" quartzHammerTint=").append(hammer.has(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA) ? "fixed" : "auto");
            ToolForge.Stats diamondLike = ToolForge.fromModPickaxe(Items.DIAMOND);
            out.append(" diamondFromPickaxe=").append(diamondLike == null ? "null" : diamondLike.durability() + "/t" + diamondLike.tier()
                    + "/s" + diamondLike.speed() + "/a" + diamondLike.attack() + "/e" + diamondLike.enchantability());
            ToolForge.Stats lapis = ToolForge.fromModPickaxe(Items.LAPIS_LAZULI);
            out.append(" lapisFromOre=").append(lapis == null ? "null" : lapis.durability() + "/t" + lapis.tier());
            out.append(" cobble=").append(ToolForge.statsFor(new ItemStack(Items.COBBLESTONE)) == null ? "rejected" : "accepted");
            out.append(" lapisStats=").append(ToolForge.statsFor(new ItemStack(Items.LAPIS_LAZULI)) == null ? "null" : ToolForge.statsFor(new ItemStack(Items.LAPIS_LAZULI)).durability());
            out.append(" stick=").append(ToolForge.fromModPickaxe(Items.STICK) == null ? "null" : "stats");
            int[] ruby = new int[16];
            for (int i = 0; i < 16; i++) ruby[i] = i < 12 ? 0xFFC0103A : 0x00000000;
            out.append(" rubyTexture=").append(Integer.toHexString(ToolForge.textureColour(ruby, 4, 4)));
        } catch (RuntimeException e) {
            out.append(" error=").append(e);
        } finally {
            ToolMaterials.load(level.getServer().getResourceManager());
        }
        com.mojang.logging.LogUtils.getLogger().info("TOOLMATTEST {}", out);
    }

    /** Granite, diorite and andesite: crusher, washer, mixer aggregate, porcelain smelting, the new recipes. */
    private static void logStonework(ServerLevel level) {
        StringBuilder out = new StringBuilder();
        try {
            for (net.minecraft.world.item.Item stone : new net.minecraft.world.item.Item[] {Items.GRANITE, Items.DIORITE, Items.ANDESITE}) {
                ItemStack in = new ItemStack(stone);
                String result = "none";
                for (CrusherRecipes.Entry e : CrusherRecipes.ENTRIES) {
                    if (e.input().test(in)) { result = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.output().get()).getPath(); break; }
                }
                out.append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stone).getPath()).append("->").append(result).append(' ');
            }
            var granite = OreWasherBlockEntity.TABLE.get(Stonework.CRUSHED_GRANITE.value());
            out.append("washGranite=").append(granite == null ? 0 : granite.size());
            out.append(" mixerAggregate=").append(new ItemStack(Stonework.CRUSHED_DIORITE.value()).is(MixerBlockEntity.AGGREGATE));
            var input = new net.minecraft.world.item.crafting.SingleRecipeInput(new ItemStack(Stonework.RAW_PORCELAIN.value()));
            out.append(" porcelain=").append(level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING, input, level)
                    .map(r -> r.value().assemble(input).getItem() == Stonework.PORCELAIN_INSULATOR.value()).orElse(false));
            int recipes = 0;
            for (String id : new String[] {"terrazzo", "factory_tiles", "raw_porcelain", "cable_with_insulators", "reinforced_concrete_from_aggregate"}) {
                var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath(FactoryCraft.MOD_ID, id));
                if (level.getServer().getRecipeManager().byKey(key).isPresent()) recipes++;
            }
            out.append(" recipes=").append(recipes).append("/5");
        } catch (RuntimeException e) {
            out.append(" error=").append(e);
        }
        com.mojang.logging.LogUtils.getLogger().info("STONETEST {}", out);
    }

    /** Audit: every registered item/block/entity has its assets, lang keys and loot table; data files all loaded. */
    private static void logAudit(ServerLevel level) {
        StringBuilder out = new StringBuilder();
        try {
            com.google.gson.JsonObject en = langFile("en_us"), es = langFile("es_es");
            java.util.List<String> noLang = new java.util.ArrayList<>(), noModel = new java.util.ArrayList<>(),
                    noState = new java.util.ArrayList<>(), noLoot = new java.util.ArrayList<>();
            int items = 0, blocks = 0;
            for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
                var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
                if (!id.getNamespace().equals(FactoryCraft.MOD_ID)) continue;
                items++;
                String key = item.getDescriptionId();
                if (!en.has(key) || !es.has(key)) noLang.add(key);
                if (!resource("/assets/factorycraft/items/" + id.getPath() + ".json")) noModel.add(id.getPath());
            }
            for (var block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
                var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
                if (!id.getNamespace().equals(FactoryCraft.MOD_ID)) continue;
                blocks++;
                if (!resource("/assets/factorycraft/blockstates/" + id.getPath() + ".json")) noState.add(id.getPath());
                boolean hasItem = block.asItem() != net.minecraft.world.item.Items.AIR;
                if (hasItem && block.getLootTable().isPresent()
                        && level.getServer().reloadableRegistries().getLootTable(block.getLootTable().get())
                                == net.minecraft.world.level.storage.loot.LootTable.EMPTY) noLoot.add(id.getPath());
            }
            for (var type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
                var id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type);
                if (!id.getNamespace().equals(FactoryCraft.MOD_ID)) continue;
                String key = type.getDescriptionId();
                if (!en.has(key) || !es.has(key)) noLang.add(key);
            }
            int recipeFiles = level.getServer().getResourceManager().listResources("recipe",
                    r -> r.getNamespace().equals(FactoryCraft.MOD_ID) && r.getPath().endsWith(".json")).size();
            long recipes = level.getServer().getRecipeManager().getRecipes().stream()
                    .filter(r -> r.id().toString().contains(FactoryCraft.MOD_ID + ":")).count();
            out.append("items=").append(items).append(" blocks=").append(blocks)
                    .append(" recipes=").append(recipes).append('/').append(recipeFiles)
                    .append(" noLang=").append(noLang).append(" noItemModel=").append(noModel)
                    .append(" noBlockstate=").append(noState).append(" noLoot=").append(noLoot);
        } catch (RuntimeException e) {
            out.append(" error=").append(e);
        }
        com.mojang.logging.LogUtils.getLogger().info("AUDITTEST {}", out);
    }

    private static com.google.gson.JsonObject langFile(String name) {
        try (var in = TerrainSelfTest.class.getResourceAsStream("/assets/factorycraft/lang/" + name + ".json")) {
            return com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            return new com.google.gson.JsonObject();
        }
    }

    private static boolean resource(String path) {
        try (var in = TerrainSelfTest.class.getResourceAsStream(path)) {
            return in != null;
        } catch (Exception e) {
            return false;
        }
    }

    private static void logBonded() {
        java.util.function.Function<String, net.minecraft.tags.TagKey<net.minecraft.world.item.Item>> tag = path ->
                net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("bonded", path));
        com.mojang.logging.LogUtils.getLogger().info(
                "BONDEDTEST loaded={} upgrades={} xpHook={} drillDigging={} titanDigging={} bladeMelee={} rifleRanged={} exoArmor={} leadArmor={}",
                BondedCompat.loaded(), BondedCompat.upgrades, BondedCompat.experienceHook,
                new ItemStack(FactoryCraft.DIAMOND_DRILL.value()).is(tag.apply("digging_equipment")),
                new ItemStack(FactoryCraft.TITAN_HAMMER.value()).is(tag.apply("digging_equipment")),
                new ItemStack(Nuclear.IRRADIATED_BLADE.value()).is(tag.apply("melee_weapons")),
                new ItemStack(Nuclear.GAMMA_RIFLE.value()).is(tag.apply("ranged_weapons")),
                new ItemStack(Gear.EXOSKELETON.value()).is(tag.apply("armors")),
                new ItemStack(Nuclear.LEAD_CHESTPLATE.value()).is(tag.apply("armors")));
    }

    private static void logResearch(ServerLevel level) {
        int points = Research.state(level).points();
        String electricity = Research.unlock(level, "electricity").getString();
        String defense = Research.unlock(level, "defense").getString();
        com.mojang.logging.LogUtils.getLogger().info("RESEARCHTEST before[{}] pointsAfterStudy={} electricity='{}' defense='{}' batteryLocked={} nodes={} pointsLeft={}",
                researchBefore, points, electricity, defense, Research.lockOf(level, new ItemStack(FactoryCraft.BATTERY_ITEM.value())) != null,
                Research.TREE.size(), Research.state(level).points());
    }

    private static void logLogistics(ServerLevel level) {
        BlockPos row = base.offset(0, 0, 16);
        int drones = level.getBlockEntity(row.offset(20, 0, 0)) instanceof DronePortBlockEntity a ? a.drones() : -1;
        java.util.List<CableCarEntity> cars = level.getEntitiesOfClass(CableCarEntity.class,
                new net.minecraft.world.phys.AABB(net.minecraft.world.phys.Vec3.atCenterOf(row.offset(95, -10, -5)), net.minecraft.world.phys.Vec3.atCenterOf(row.offset(135, 10, 5))));
        String car = cars.isEmpty() ? "none" : String.format(java.util.Locale.ROOT, "x=%.1f y=%.1f", cars.get(0).getX() - row.getX(), cars.get(0).getY() - row.getY());
        int fuel = level.getBlockEntity(row.offset(80, 0, 0)) instanceof GarageBlockEntity g ? GarageBlockEntity.fuelOf(g.getItem(0)) : -2;
        com.mojang.logging.LogUtils.getLogger().info("LOGISTICSTEST storage[{}] droneB=[{}] dronesHomeA={} garage[{}] garageFuelNow={} cableCars={} car={}",
                storageResult, outputs(level, row.offset(60, 0, 0)), drones, garageResult, fuel, cars.size(), car);
    }

    private static String tank(ServerLevel level, BlockPos pos, int slot) {
        return level.getBlockEntity(pos) instanceof FluidStorage.Holder holder ? String.valueOf(holder.fluids().amount(slot)) : "none";
    }

    private static void logFarm(ServerLevel level) {
        BlockPos greenhouse = base.offset(290, 0, 0);
        int young = 0;
        for (int i = 0; i < 6; i++) {
            BlockState crop = level.getBlockState(greenhouse.offset(-2 + i, -1, 2));
            if (crop.is(Blocks.WHEAT) && !((net.minecraft.world.level.block.CropBlock) Blocks.WHEAT).isMaxAge(crop)) young++;
        }
        com.mojang.logging.LogUtils.getLogger().info(
                "FARMTEST greenhouse=[{}] notRipe={} wet={} tank={} extracted={} lowerTank={} desalinator=[{}] intake={} fresh={} sideTank={} contaminatedLeft={} plantWater={} sewerTank={} saltMelts={}",
                outputs(level, greenhouse), young,
                level.getBlockState(greenhouse.offset(0, -2, 2)).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.MOISTURE),
                tank(level, base.offset(300, 0, 0), 0), tankExtracted, tank(level, base.offset(300, -1, 0), 0),
                outputs(level, base.offset(310, 0, 0)), tank(level, base.offset(310, 0, 0), 0), tank(level, base.offset(310, 0, 0), 1),
                tank(level, base.offset(311, 0, 0), 0),
                count(level, base.offset(318, -1, -2), base.offset(322, -1, 2), Nuclear.CONTAMINATED_SOIL.value()),
                tank(level, base.offset(320, 0, 0), 0), tank(level, base.offset(330, -1, 0), 0),
                new ItemStack(FactoryCraft.SALT.value()).is(net.minecraft.tags.ItemTags.create(net.minecraft.resources.Identifier.fromNamespaceAndPath("c", "dusts/salt"))));
    }

    private static String outputs(ServerLevel level, BlockPos pos) {
        StringBuilder out = new StringBuilder();
        if (level.getBlockEntity(pos) instanceof MachineBlockEntity be) {
            for (int i = 0; i < be.getContainerSize(); i++) if (!be.getItem(i).isEmpty()) out.append(be.getItem(i)).append(' ');
        }
        return out.toString().trim();
    }

    private static void setUpMaterials(ServerLevel level) {
        BlockPos smelter = base.offset(200, 0, 0);
        powered(level, smelter, Materials.ALLOY_SMELTER.value());
        if (level.getBlockEntity(smelter) instanceof AlloySmelterBlockEntity be) {
            be.setItem(0, new ItemStack(Items.COAL, 4));
            be.setItem(1, new ItemStack(Items.IRON_INGOT, 2));
        }
    }

    private static int count(ServerLevel level, BlockPos from, BlockPos to, Block block) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) if (level.getBlockState(pos).is(block)) n++;
        return n;
    }

    private static void check(ServerLevel level) {
        BlockPos leveler = base.offset(40, 0, 0);
        BlockPos quarry = base.offset(80, 0, 0);
        BlockPos drain = base.offset(120, 0, 0);
        BlockPos builder = base.offset(160, 0, 0);
        Direction front = level.getBlockState(builder).getValue(MachineBlock.FACING);
        int built = 0;
        for (BlockPos pos : BlockPos.betweenClosed(builder.offset(-6, 0, -6), builder.offset(6, 1, 6))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.COBBLESTONE) || state.is(Blocks.OAK_PLANKS)) built++;
        }
        com.mojang.logging.LogUtils.getLogger().info(
                "TERRAINTEST filled={}/243 levelled={}/27-left quarried={}/75-left drained={}/9-left built={}/18 front={}",
                count(level, base.offset(-4, -3, -4), base.offset(4, -1, 4), Blocks.DIRT),
                count(level, leveler.offset(-1, 0, 2), leveler.offset(1, 2, 4), Blocks.STONE),
                count(level, quarry.offset(-2, -3, -2), quarry.offset(2, -1, 2), Blocks.STONE),
                level.getFluidState(drain.offset(2, -1, 0)).isEmpty() ? 0
                        : count(level, drain.offset(1, -1, -1), drain.offset(3, -1, 1), Blocks.WATER),
                built, front);
        if (level.getBlockEntity(builder) instanceof BuilderBlockEntity be) {
            com.mojang.logging.LogUtils.getLogger().info("TERRAINTEST builder {}", be.debugState(level));
        }
        if (level.getBlockEntity(base.offset(200, 0, 0)) instanceof AlloySmelterBlockEntity be) {
            StringBuilder out = new StringBuilder();
            for (int i = 2; i < be.getContainerSize(); i++) if (!be.getItem(i).isEmpty()) out.append(be.getItem(i)).append(' ');
            var features = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.PLACED_FEATURE);
            int ores = 0;
            for (Materials.Metal m : Materials.METALS) {
                if (features.get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.PLACED_FEATURE,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath(FactoryCraft.MOD_ID, m.name() + "_ore"))).isPresent()) ores++;
            }
            var tin = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                    net.minecraft.resources.Identifier.fromNamespaceAndPath("c", "ingots/tin"));
            int exotic = 0;
            for (String ore : new String[] {"igneous_ore", "sulfur_ore", "cobalt_ore", "voidnite_ore"}) {
                if (features.get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.PLACED_FEATURE,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath(FactoryCraft.MOD_ID, ore))).isPresent()) exotic++;
            }
            com.mojang.logging.LogUtils.getLogger().info("EXOTICTEST features={}/4 soulFuelBurn={} purpurCrushes={} alloyRecipes={}",
                    exotic, level.fuelValues().burnDuration(new ItemStack(Exotic.SOUL_FUEL.value())),
                    CrusherRecipes.resultFor(new ItemStack(Items.PURPUR_BLOCK)), AlloySmelterBlockEntity.RECIPES.size());
            ItemStack cobalt = new ItemStack(Exotic.COBALT_INGOT.value(), 3);
            ItemStack drill = ToolForge.forge(ToolForge.Kind.DRILL, cobalt, ToolForge.statsFor(cobalt), level.registryAccess());
            ItemStack tinIngot = new ItemStack(Materials.TIN.ingot().value());
            ItemStack tinHammer = ToolForge.forge(ToolForge.Kind.HAMMER, tinIngot, ToolForge.statsFor(tinIngot), level.registryAccess());
            ItemStack igneous = new ItemStack(Exotic.IGNEOUS_CRYSTAL.value());
            ItemStack multitool = ToolForge.forge(ToolForge.Kind.MULTITOOL, igneous, ToolForge.statsFor(igneous), level.registryAccess());
            var smelt = level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING,
                    new net.minecraft.world.item.crafting.SingleRecipeInput(new ItemStack(Items.RAW_IRON)), level);
            com.mojang.logging.LogUtils.getLogger().info(
                    "FORGETEST name={} durability={} cobaltMinesObsidian={} tinMinesObsidian={} tinMinesStone={} multitoolLogs={} multitoolTrait={} stickMaterial={} smeltRawIron={}",
                    drill.getHoverName().getString(), drill.getMaxDamage(),
                    drill.isCorrectToolForDrops(net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState()),
                    tinHammer.isCorrectToolForDrops(net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState()),
                    tinHammer.isCorrectToolForDrops(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()),
                    multitool.getDestroySpeed(net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState()),
                    ToolForge.trait(multitool), ToolForge.statsFor(new ItemStack(Items.STICK)),
                    smelt.map(r -> r.value().assemble(new net.minecraft.world.item.crafting.SingleRecipeInput(new ItemStack(Items.RAW_IRON))).toString()).orElse("none"));
            // A mod like Bonded rebuilding the drill from its defaults (iron durability plus 40 of its own, iron damage).
            ItemStack reset = drill.copy();
            int defaultMax = reset.getItem().components().getOrDefault(net.minecraft.core.component.DataComponents.MAX_DAMAGE, 0);
            reset.set(net.minecraft.core.component.DataComponents.MAX_DAMAGE, defaultMax + 40);
            reset.set(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,
                    reset.getItem().components().getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,
                            net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY));
            boolean restored = ToolForge.restoreForgedStats(reset);
            boolean again = ToolForge.restoreForgedStats(reset);
            double resetDamage = 0;
            for (var entry : reset.getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,
                    net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY).modifiers()) {
                if (entry.attribute().value() == net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE.value()) resetDamage += entry.modifier().amount();
            }
            com.mojang.logging.LogUtils.getLogger().info("FORGEKEEPTEST restored={} secondPassChanged={} max={} (expect {}) damage={} (expect {}) defaultHasMax={} defaultHasDamage={} ironHammerDefaultMax={}",
                    restored, again, reset.getMaxDamage(), ToolForge.statsFor(cobalt).durability() + 40, resetDamage,
                    ToolForge.Kind.DRILL.damage + ToolForge.statsFor(cobalt).attack(),
                    drill.getItem().getDefaultInstance().has(net.minecraft.core.component.DataComponents.MAX_DAMAGE),
                    drill.getItem().getDefaultInstance().has(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS),
                    FactoryCraft.IRON_HAMMER.value().getDefaultInstance().getMaxDamage());
            logFarm(level);
            logLogistics(level);
            logDefense(level);
            logFlint(level);
            logEnvironment(level);
            logEndgame(level);
            logResearch(level);
            logBonded();
            logModules(level, base);
            logMachineRecipes();
            logAssembler(level, base);
            logBuses(level, base);
            logSides(level, base);
            logFuels(level, base);
            logOilFields(level, base);
            logChemicalBath(level, base);
            logTankGauge(level, base);
            logEnchanting();
            logAdvancements(level);
            logDiagnostics(level, base);
            logFurnaces(level, base);
            logToolMaterials(level);
            logStonework(level);
            logAudit(level);
            int turbineRate = level.getBlockEntity(base.offset(240, 0, 0)) instanceof Energy.Source t ? t.rate() : -1;
            int photonRate = level.getBlockEntity(base.offset(250, 0, 0)) instanceof Energy.Source t ? t.rate() : -1;
            com.mojang.logging.LogUtils.getLogger().info(
                    "ENERGYTEST turbine={} photon={} refinery=[{}] fermenter=[{}] generatorStored={} dieselBurn={} biofuelBurn={} oilHere={}",
                    turbineRate, photonRate, outputs(level, base.offset(260, 0, 0)), outputs(level, base.offset(270, 0, 0)),
                    level.getBlockEntity(base.offset(280, 0, 0)) instanceof Energy.Source g ? g.stored() : -1,
                    level.fuelValues().burnDuration(new ItemStack(FactoryCraft.DIESEL.value())),
                    level.fuelValues().burnDuration(new ItemStack(FactoryCraft.BIOFUEL.value())),
                    OilDeposits.richness(level, net.minecraft.world.level.ChunkPos.containing(base)));
            com.mojang.logging.LogUtils.getLogger().info("MATERIALSTEST smelter={} oreFeatures={}/4 tinTagged={} pressWire={}",
                    out, ores, new ItemStack(Materials.TIN.ingot().value()).is(tin),
                    PressBlockEntity.RECIPES.stream().anyMatch(r -> r.output().get() == Materials.COPPER_WIRE.value()));
        }
    }
}
