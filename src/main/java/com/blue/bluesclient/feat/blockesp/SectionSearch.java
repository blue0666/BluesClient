package com.blue.bluesclient.feat.blockesp;

import com.blue.bluesclient.feat.blockesp.glow.BlockBatch;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import java.util.*;
import java.util.concurrent.*;

/** One client world and one immutable block filter. Only SectionSnapshot.scan runs off-thread. */
final class SectionSearch implements AutoCloseable {
    private static final int MAX_IN_FLIGHT = 32;
    private static final int MAX_CAPTURES = 64;
    private static final long CAPTURE_BUDGET_NS = 1_000_000L;

    final WorldClient world;
    final Set<Block> targets;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "BluesClient block search");
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        return thread;
    });
    private final Long2ObjectOpenHashMap<Section> sections = new Long2ObjectOpenHashMap<>();
    private final List<Section> nearby = new ArrayList<>();
    private final List<Section> initial = new ArrayList<>();
    private final List<Section> pending = new ArrayList<>(MAX_IN_FLIGHT);
    private final Set<Section> hits = new LinkedHashSet<>();
    private BlockPos origin;
    private int radius, cursor, audit;
    private boolean dirty = true;

    SectionSearch(WorldClient world, Set<Block> targets) {
        this.world = world;
        this.targets = targets;
    }

    void tick(BlockPos center, int range) {
        if (origin == null || radius != range || origin.getX() >> 4 != center.getX() >> 4
                || origin.getY() >> 4 != center.getY() >> 4 || origin.getZ() >> 4 != center.getZ() >> 4) {
            dirty = true;
        }
        origin = center;
        radius = range;
        if (dirty) rebuildWindow();
        acceptCompleted();

        // The queue is bounded even during teleports. Always let at least one section progress.
        long start = System.nanoTime();
        int count = 0;
        while (cursor < initial.size() && pending.size() < MAX_IN_FLIGHT && count < MAX_CAPTURES) {
            submit(initial.get(cursor++));
            count++;
            if (System.nanoTime() - start >= CAPTURE_BUDGET_NS) break;
        }
        // Repair changes made by mods which write storage directly, without rescanning every tick.
        if (count == 0 && cursor == initial.size() && !nearby.isEmpty() && pending.size() < MAX_IN_FLIGHT) {
            if (audit >= nearby.size()) audit = 0;
            Section section = nearby.get(audit++);
            if (section.job == null) submit(section);
        }
    }

    // Cover every possible player position in the current 16³ cell. Exact range is applied at draw time.
    private void rebuildWindow() {
        int cx = origin.getX() >> 4, cy = origin.getY() >> 4, cz = origin.getZ() >> 4;
        int extent = (radius + 15) >> 4;
        int radiusSq = radius * radius;
        nearby.clear();
        initial.clear();
        for (Section section : sections.values()) section.inRange = false;
        for (int x = cx - extent; x <= cx + extent; x++) {
            for (int z = cz - extent; z <= cz + extent; z++) {
                int horizontal = gapSq(x - cx) + gapSq(z - cz);
                if (horizontal > radiusSq) continue;
                Chunk chunk = world.getChunkProvider().getLoadedChunk(x, z);
                if (chunk == null) continue;
                ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
                for (int y = Math.max(0, cy - extent); y <= Math.min(storage.length - 1, cy + extent); y++) {
                    if (horizontal + gapSq(y - cy) > radiusSq) continue;
                    long key = key(x, y, z);
                    Section section = sections.get(key);
                    if (section == null || section.chunk != chunk) {
                        if (section != null) hits.remove(section);
                        section = new Section(chunk, y);
                        sections.put(key, section);
                    }
                    section.inRange = true;
                    // Keep null slots in the audit ring. A mod can create storage without setBlockState.
                    nearby.add(section);
                    if (!section.started && storage[y] != null) initial.add(section);
                }
            }
        }
        Iterator<Section> it = sections.values().iterator();
        while (it.hasNext()) {
            Section section = it.next();
            if (!section.inRange) {
                it.remove();
                hits.remove(section);
            }
        }
        initial.sort(Comparator.comparingDouble(section -> section.distanceSq(origin)));
        cursor = 0;
        dirty = false;
    }

    static int gapSq(int sectionDelta) {
        // Coordinates in a late/distant packet must not overflow the squared distance.
        int gap = Math.max(0, Math.min(1024, Math.abs(sectionDelta)) * 16 - 15);
        return gap * gap;
    }

    // Minecraft 1.12 has 16 vertical sections and signed chunk coordinates within ±1,875,000.
    static long key(int x, int y, int z) {
        return ((long) x << 32) | ((z & 0x0FFFFFFFL) << 4) | y;
    }

    private void submit(Section section) {
        SectionSnapshot snapshot = SectionSnapshot.capture(section.storage(), targets);
        section.started = true;
        if (snapshot == SectionSnapshot.EMPTY) {
            section.matches.clear();
            hits.remove(section);
            return;
        }
        section.job = CompletableFuture.supplyAsync(snapshot::scan, worker);
        pending.add(section);
    }

    private void acceptCompleted() {
        for (Iterator<Section> it = pending.iterator(); it.hasNext();) {
            Section section = it.next();
            if (!section.job.isDone()) continue;
            it.remove();
            // An unload, a packet replacing this section, or moving away retires this exact entry.
            if (sections.get(section.key) != section) continue;
            section.matches.replace(section.job.getNow(null));
            section.job = null;
            track(section);
        }
    }

    private void track(Section section) {
        if (section.matches.isEmpty()) hits.remove(section);
        else hits.add(section);
    }

    void update(Chunk chunk, BlockPos pos, IBlockState state) {
        int y = pos.getY() >> 4;
        if (y < 0 || y >= 16) return;
        Section section = sections.get(key(chunk.x, y, chunk.z));
        boolean match = targets.contains(state.getBlock());
        if (section == null || section.chunk != chunk) {
            if (match && intersects(chunk.x, y, chunk.z)) dirty = true;
            return;
        }
        int index = (pos.getY() & 15) << 8 | (pos.getZ() & 15) << 4 | (pos.getX() & 15);
        section.matches.edit(index, match, section.job != null);
        track(section);
    }

    private boolean intersects(int x, int y, int z) {
        return origin != null && gapSq(x - (origin.getX() >> 4)) + gapSq(y - (origin.getY() >> 4))
                + gapSq(z - (origin.getZ() >> 4)) <= radius * radius;
    }

    void invalidate(Chunk chunk, int mask) {
        for (int y = 0; y < 16; y++) {
            if ((mask & 1 << y) == 0 || !intersects(chunk.x, y, chunk.z)) continue;
            Section removed = sections.remove(key(chunk.x, y, chunk.z));
            if (removed != null) hits.remove(removed);
            dirty = true;
        }
    }

    void unload(Chunk chunk) {
        for (int y = 0; y < 16; y++) {
            long key = key(chunk.x, y, chunk.z);
            Section section = sections.get(key);
            if (section != null && section.chunk == chunk) {
                sections.remove(key);
                hits.remove(section);
                dirty = true;
            }
        }
    }

    boolean hasTargets() {
        return !hits.isEmpty();
    }

    void collectVisible(Frustum frustum, Map<Integer, BlockBatch> output) {
        int radiusSq = radius * radius;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (Section section : hits) {
            ExtendedBlockStorage storage = section.storage();
            if (storage == null) continue;
            int bx = section.chunk.x << 4, by = section.y << 4, bz = section.chunk.z << 4;
            if (frustum != null && !frustum.isBoxInFrustum(bx - 1, by - 1, bz - 1, bx + 17, by + 17, bz + 17)) continue;
            int lastColor = BlockEspRules.NONE;
            BlockBatch group = null;
            for (int i = section.matches.next(0); i >= 0; i = section.matches.next(i + 1)) {
                int x = bx + (i & 15), y = by + (i >> 8), z = bz + ((i >> 4) & 15);
                if (origin.distanceSq(x, y, z) > radiusSq) continue;
                if (frustum != null && !frustum.isBoxInFrustum(x - 1, y - 1, z - 1, x + 2, y + 2, z + 2)) continue;
                IBlockState state = storage.get(x & 15, y & 15, z & 15);
                Block block = state.getBlock();
                if (!targets.contains(block) || block.hasTileEntity(state)) continue;
                pos.setPos(x, y, z);
                int rgb = BlockEspRules.color(world, pos, block, null);
                if (rgb == BlockEspRules.NONE) continue;
                if (rgb != lastColor) {
                    group = output.computeIfAbsent(rgb, key -> new BlockBatch());
                    lastColor = rgb;
                }
                group.add(pos);
            }
        }
    }

    @Override
    public void close() {
        worker.shutdownNow();
        pending.clear();
        nearby.clear();
        initial.clear();
        sections.clear();
        hits.clear();
    }

    private static final class Section {
        final Chunk chunk;
        final int y;
        final long key;
        final SectionMatches matches = new SectionMatches();
        boolean started, inRange;
        CompletableFuture<BitSet> job;

        Section(Chunk chunk, int y) {
            this.chunk = chunk;
            this.y = y;
            key = key(chunk.x, y, chunk.z);
        }

        ExtendedBlockStorage storage() {
            return chunk.getBlockStorageArray()[y];
        }

        double distanceSq(BlockPos pos) {
            return pos.distanceSq(chunk.x * 16 + 8, y * 16 + 8, chunk.z * 16 + 8);
        }
    }
}
