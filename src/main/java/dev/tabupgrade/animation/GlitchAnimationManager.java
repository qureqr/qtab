package dev.tabupgrade.animation;

import dev.tabupgrade.cosmetic.ResolvedTabStyle;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

/**
 * Main-thread-only state machine for sparse server-side glitch animation.
 *
 * <p>Idle tracks do not request renders. A player is returned by {@link #advance(long)}
 * only when at least one of their visible frames actually changed.</p>
 */
public final class GlitchAnimationManager {
    private static final Set<String> PREFIXES = Set.of("glitch");
    private static final Set<String> SUFFIXES = Set.of(
            "glitch", "glitch_red", "glitch_blue", "glitch_purple"
    );
    private static final Set<String> BACKGROUNDS = Set.of(
            "glitch_red", "glitch_blue", "glitch_purple"
    );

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

        EnumMap<GlitchElement, String> selected = new EnumMap<>(GlitchElement.class);
        if (PREFIXES.contains(style.prefix().id())) {
            selected.put(GlitchElement.PREFIX, style.prefix().id());
        }
        if (SUFFIXES.contains(style.suffix().id())) {
            selected.put(GlitchElement.SUFFIX, style.suffix().id());
        }
        if (BACKGROUNDS.contains(style.background().id())) {
            selected.put(GlitchElement.BACKGROUND, style.background().id());
        }
        if (selected.isEmpty()) {
            players.remove(playerId);
            return;
        }

        PlayerState state = players.computeIfAbsent(playerId, ignored -> new PlayerState());
        state.tracks.keySet().removeIf(element -> !selected.containsKey(element));
        for (Map.Entry<GlitchElement, String> entry : selected.entrySet()) {
            Track existing = state.tracks.get(entry.getKey());
            if (existing == null || !existing.cosmeticId.equals(entry.getValue())) {
                state.tracks.put(entry.getKey(), newTrack(
                        playerId, entry.getKey(), entry.getValue(), currentTick
                ));
            }
        }
    }

    /** Advances due state machines and returns only players whose visible frame changed. */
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

    private Track newTrack(UUID playerId, GlitchElement element, String cosmeticId, long currentTick) {
        long elementSeed = mix(seed ^ playerId.getMostSignificantBits()
                ^ Long.rotateLeft(playerId.getLeastSignificantBits(), 21)
                ^ (0x9E3779B97F4A7C15L * (element.ordinal() + 1L)));
        SplittableRandom random = new SplittableRandom(elementSeed);
        return new Track(cosmeticId, element, random, GlitchFrame.IDLE,
                currentTick + timing.idleTicks(element, random));
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    private static final class PlayerState {
        private final EnumMap<GlitchElement, Track> tracks = new EnumMap<>(GlitchElement.class);
    }

    private static final class Track {
        private final String cosmeticId;
        private final GlitchElement element;
        private final SplittableRandom random;
        private GlitchFrame frame;
        private long nextTransitionTick;

        private Track(String cosmeticId, GlitchElement element, SplittableRandom random,
                      GlitchFrame frame, long nextTransitionTick) {
            this.cosmeticId = cosmeticId;
            this.element = element;
            this.random = random;
            this.frame = frame;
            this.nextTransitionTick = nextTransitionTick;
        }

        private boolean advance(long currentTick, Timing timing) {
            GlitchFrame before = frame;
            while (currentTick >= nextTransitionTick) {
                frame = switch (frame) {
                    case IDLE -> GlitchFrame.TEAR;
                    case TEAR -> GlitchFrame.ECHO;
                    case ECHO -> GlitchFrame.FRAGMENT;
                    case FRAGMENT -> GlitchFrame.RECOVERY;
                    case RECOVERY -> GlitchFrame.IDLE;
                };
                nextTransitionTick += frame == GlitchFrame.IDLE
                        ? timing.idleTicks(element, random)
                        : timing.frameTicks();
            }
            return before != frame;
        }
    }

    /** Tick ranges are inclusive; defaults produce a four-tick (200 ms) burst. */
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
