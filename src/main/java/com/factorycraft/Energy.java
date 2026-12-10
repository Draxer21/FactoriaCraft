package com.factorycraft;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * FactoryCraft power: generators store energy, cables carry it, and machines
 * pull it through any connected cable network (or straight from a generator
 * touching them). Networks are rescanned every couple of seconds.
 */
public final class Energy {
    private Energy() {}

    /** Something that stores energy machines can draw from (the diesel generator). */
    public interface Source {
        /** Takes up to {@code max} energy; returns how much was taken. */
        int extract(int max);

        int stored();

        /** Sets the stored energy directly (used to undo a cancelled transfer to another mod). */
        void setStored(int value);

        int capacity();

        /** Energy made per tick right now (for the meter). */
        default int rate() {
            return 0;
        }

        /** Batteries only store: they don't count as generators and don't charge each other. */
        default boolean isStorage() {
            return false;
        }
    }

    /** A machine that runs on power (cables connect to it). */
    public interface Consumer {
        /** Its link, through which other mods' FE also comes in (see ModCompat). */
        default @org.jspecify.annotations.Nullable Link energyLink() {
            return null;
        }
    }

    private static final int RESCAN_TICKS = 40;
    private static final int MAX_CABLES = 1024;

    /** True if a cable should visually connect to this block entity. */
    public static boolean connectsTo(BlockEntity be) {
        return be instanceof Source || be instanceof Consumer;
    }

    /** A machine's cached view of the generators it can reach. */
    public static final class Link {
        private final BlockEntity owner;
        private boolean generatorsOnly;
        private List<BlockPos> sources = List.of();
        private long nextScan;

        /** FE pushed in by other mods; used before the FactoryCraft network. Not saved (it's small). */
        private final net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler feInput =
                new net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler(10_000, 2_000, 0);

        public Link(BlockEntity owner) {
            this.owner = owner;
        }

        public net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler feInput() {
            return feInput;
        }

        /** A link that only draws from generators, never from batteries (used by batteries). */
        public Link generatorsOnly() {
            this.generatorsOnly = true;
            return this;
        }

        /** Draws up to {@code amount} from the network; returns what it got. */
        public int draw(Level level, int amount) {
            int buffered = feInput.getAmountAsInt();
            int got = Math.min(buffered, amount);
            if (got > 0) feInput.set(buffered - got);
            if (got >= amount) return got;
            refresh(level);
            for (BlockPos pos : sources) {
                if (got >= amount) break;
                if (level.getBlockEntity(pos) instanceof Source source && !(generatorsOnly && source.isStorage())) {
                    got += source.extract(amount - got);
                }
            }
            return got;
        }

        /** Energy stored across the reachable generators (for the screen). */
        public int stored(Level level) {
            refresh(level);
            int total = 0;
            for (BlockPos pos : sources) {
                if (level.getBlockEntity(pos) instanceof Source source) total += source.stored();
            }
            return total;
        }

        public int capacity(Level level) {
            refresh(level);
            int total = 0;
            for (BlockPos pos : sources) {
                if (level.getBlockEntity(pos) instanceof Source source) total += source.capacity();
            }
            return total;
        }

        private void refresh(Level level) {
            if (level.getGameTime() < nextScan) return;
            nextScan = level.getGameTime() + RESCAN_TICKS;
            sources = scan(level, owner.getBlockPos());
        }
    }

    /** Everything on a cable network, for the energy meter. */
    public record Network(List<BlockPos> sources, List<BlockPos> consumers, int cables) {}

    public static Network survey(Level level, BlockPos start) {
        List<BlockPos> sources = new ArrayList<>();
        List<BlockPos> consumers = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        if (level.getBlockEntity(start) instanceof Source) sources.add(start);
        if (level.getBlockEntity(start) instanceof Consumer) consumers.add(start);
        int cables = 0;
        while (!queue.isEmpty() && cables < MAX_CABLES) {
            BlockPos pos = queue.poll();
            boolean isCable = pos.equals(start) || level.getBlockState(pos).getBlock() instanceof CableBlock;
            if (!isCable) continue;
            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                if (!seen.add(next) || !level.isLoaded(next)) continue; // never load chunks while walking
                if (level.getBlockState(next).getBlock() instanceof CableBlock) {
                    queue.add(next);
                    cables++;
                } else if (level.getBlockEntity(next) instanceof Source) {
                    sources.add(next);
                } else if (level.getBlockEntity(next) instanceof Consumer) {
                    consumers.add(next);
                }
            }
        }
        return new Network(sources, consumers, cables);
    }

    /** Breadth-first walk over cables from {@code start}, collecting every generator touched. */
    public static List<BlockPos> scan(Level level, BlockPos start) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        int cables = 0;
        while (!queue.isEmpty() && cables < MAX_CABLES) {
            BlockPos pos = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                if (!seen.add(next) || !level.isLoaded(next)) continue; // never load chunks while walking
                if (level.getBlockState(next).getBlock() instanceof CableBlock) {
                    queue.add(next);
                    cables++;
                } else if (level.getBlockEntity(next) instanceof Source) {
                    found.add(next);
                }
            }
        }
        return found;
    }
}
