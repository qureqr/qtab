package dev.tabupgrade.animation;

import dev.tabupgrade.animation.CosmeticAnimationCatalog.AnimationSpec;
import dev.tabupgrade.cosmetic.Cosmetic;
import dev.tabupgrade.cosmetic.ResolvedTabStyle;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

/** Main-thread sparse scheduler for rare server-selected GLITCH bursts. */
public final class GlitchAnimationManager {
    private final Map<UUID, PlayerState> players = new HashMap<>();
    private final long seed;
    private final Timing timing;

    public GlitchAnimationManager() {
        this(System.nanoTime(), Timing.defaults());
    }

    public GlitchAnimationManager(long seed, Timing timing) {
        this.seed = seed;
        this.timing = timing;
    }

    /** Synchronizes selections without resolving permissions or querying LuckPerms. */
    public void sync(UUID playerId, ResolvedTabStyle style, boolean enabled, long currentTick) {
        if (!enabled) {
            players.remove(playerId);
            return;
        }

        EnumMap<GlitchElement, Selection> selected = new EnumMap<>(GlitchElement.class);
        addServerTrack(selected, GlitchElement.PREFIX, style.prefix());
        addServerTrack(selected, GlitchElement.SUFFIX, style.suffix());
        addServerTrack(selected, GlitchElement.BACKGROUND, style.background());
        if (selected.isEmpty()) {
            players.remove(playerId);
            return;
        }

        PlayerState state = players.computeIfAbsent(playerId, ignored -> new PlayerState());
        state.tracks.keySet().removeIf(element -> !selected.containsKey(element));
        for (Map.Entry<GlitchElement, Selection> entry : selected.entrySet()) {
            Track existing = state.tracks.get(entry.getKey());
            Selection selection = entry.getValue();
            if (existing == null
                    || !existing.cosmeticId.equals(selection.cosmeticId())
                    || !existing.spec.equals(selection.spec())) {
                state.tracks.put(entry.getKey(), newTrack(
                        playerId, entry.getKey(), selection.cosmeticId(), selection.spec(), currentTick
                ));
            }
        }
    }

    private static void addServerTrack(
            EnumMap<GlitchElement, Selection> selected,
            GlitchElement element,
            Cosmetic cosmetic
    ) {
        CosmeticAnimationCatalog.spec(cosmetic)
                .filter(AnimationSpec::requiresServerFrames)
                .ifPresent(spec -> selected.put(element, new Selection(cosmetic.id(), spec)));
    }

    /** Returns only players whose visible frame changed on this tick. */
    public Set<UUID> advance(long currentTick) {
        Set<UUID> changedPlayers = new HashSet<>();
        for (Map.Entry<UUID, PlayerState> player : players.entrySet()) {
            boolean changed = false;
            for (Track track : player.getValue().tracks.values()) {
                changed |= track.advance(currentTick, timing);
            }
            if (changed) changedPlayers.add(player.getKey());
        }
        return Set.copyOf(changedPlayers);
    }

    public GlitchAnimationFrames frames(UUID playerId) {
        PlayerState state = players.get(playerId);
        if (state == null) return GlitchAnimationFrames.staticFrames();
        EnumMap<GlitchElement, GlitchFrame> result = new EnumMap<>(GlitchElement.class);
        state.tracks.forEach((element, track) -> result.put(element, track.frame));
        return new GlitchAnimationFrames(result);
    }

    public GlitchAnimationSnapshot snapshot(UUID playerId) {
        PlayerState state = players.get(playerId);
        if (state == null) return new GlitchAnimationSnapshot(Map.of());
        EnumMap<GlitchElement, GlitchAnimationSnapshot.ElementState> result =
                new EnumMap<>(GlitchElement.class);
        state.tracks.forEach((element, track) -> result.put(element,
                new GlitchAnimationSnapshot.ElementState(
                        track.cosmeticId, track.frame, track.nextTransitionTick
                )));
        return new GlitchAnimationSnapshot(result);
    }

    public void forget(UUID playerId) {
        players.remove(playerId);
    }

    public void clear() {
        players.clear();
    }

    private Track newTrack(
            UUID playerId,
            GlitchElement element,
            String cosmeticId,
            AnimationSpec spec,
            long currentTick
    ) {
        long elementSeed = mix(seed ^ playerId.getMostSignificantBits()
                ^ Long.rotateLeft(playerId.getLeastSignificantBits(), 21)
                ^ cosmeticId.hashCode()
                ^ (0x9E3779B97F4A7C15L * (element.ordinal() + 1L)));
        SplittableRandom random = new SplittableRandom(elementSeed);
        return new Track(cosmeticId, element, spec, random, GlitchFrame.IDLE,
                currentTick + timing.idleTicks(element, random));
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    private record Selection(String cosmeticId, AnimationSpec spec) {
    }

    private static final class PlayerState {
        private final EnumMap<GlitchElement, Track> tracks = new EnumMap<>(GlitchElement.class);
    }

    private static final class Track {
        private final String cosmeticId;
        private final GlitchElement element;
        private final AnimationSpec spec;
        private final SplittableRandom random;
        private GlitchFrame frame;
        private long nextTransitionTick;

        private Track(
                String cosmeticId,
                GlitchElement element,
                AnimationSpec spec,
                SplittableRandom random,
                GlitchFrame frame,
                long nextTransitionTick
        ) {
            this.cosmeticId = cosmeticId;
            this.element = element;
            this.spec = spec;
            this.random = random;
            this.frame = frame;
            this.nextTransitionTick = nextTransitionTick;
        }

        private boolean advance(long currentTick, Timing timing) {
            GlitchFrame before = frame;
            while (currentTick >= nextTransitionTick) {
                frame = nextBurstFrame(frame);
                nextTransitionTick += frame == GlitchFrame.IDLE
                        ? timing.idleTicks(element, random)
                        : timing.frameTicks();
            }
            return before != frame;
        }

        private static GlitchFrame nextBurstFrame(GlitchFrame current) {
            return switch (current) {
                case IDLE -> GlitchFrame.TEAR;
                case TEAR -> GlitchFrame.ECHO;
                case ECHO -> GlitchFrame.FRAGMENT;
                case FRAGMENT -> GlitchFrame.RECOVERY;
                case RECOVERY -> GlitchFrame.IDLE;
                default -> throw new IllegalStateException("Unexpected non-burst frame " + current);
            };
        }
    }

    /** Tick ranges are inclusive and used only by BURST animations. */
    public record Timing(
            int prefixMinIdleTicks, int prefixMaxIdleTicks,
            int suffixMinIdleTicks, int suffixMaxIdleTicks,
            int backgroundMinIdleTicks, int backgroundMaxIdleTicks,
            int frameTicks
    ) {
        public Timing {
            requireRange(prefixMinIdleTicks, prefixMaxIdleTicks, "prefix");
            requireRange(suffixMinIdleTicks, suffixMaxIdleTicks, "suffix");
            requireRange(backgroundMinIdleTicks, backgroundMaxIdleTicks, "background");
            if (frameTicks < 1) throw new IllegalArgumentException("frameTicks must be positive");
        }

        public static Timing defaults() {
            return new Timing(60, 100, 50, 90, 80, 140, 1);
        }

        private int idleTicks(GlitchElement element, SplittableRandom random) {
            return switch (element) {
                case PREFIX -> between(random, prefixMinIdleTicks, prefixMaxIdleTicks);
                case SUFFIX -> between(random, suffixMinIdleTicks, suffixMaxIdleTicks);
                case BACKGROUND -> between(random, backgroundMinIdleTicks, backgroundMaxIdleTicks);
            };
        }

        private static int between(SplittableRandom random, int minimum, int maximum) {
            return minimum == maximum ? minimum : random.nextInt(minimum, maximum + 1);
        }

        private static void requireRange(int minimum, int maximum, String name) {
            if (minimum < 1 || maximum < minimum) {
                throw new IllegalArgumentException(name + " idle tick range is invalid");
            }
        }
    }
}
