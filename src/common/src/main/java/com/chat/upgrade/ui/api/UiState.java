package com.chat.upgrade.ui.api;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/** Active pseudo-state flags for one node during style resolution. */
public final class UiState {
    private static final int HOVER = 1;
    private static final int SELECTED = 2;
    private static final int DISABLED = 4;
    private static final int OPEN = 8;
    private static final UiState[] CANONICAL = new UiState[16];

    static {
        for (int mask = 0; mask < CANONICAL.length; mask++) {
            CANONICAL[mask] = new UiState(mask, null);
        }
    }

    public static final UiState EMPTY = CANONICAL[0];

    private final int mask;
    private final Set<String> extra;
    private final int hash;
    private Set<String> flagsView;

    private UiState(int mask, Set<String> extra) {
        this.mask = mask;
        this.extra = extra;
        this.hash = 31 * mask + (extra == null ? 0 : extra.hashCode());
    }

    private static int bitFor(String flag) {
        return switch (flag) {
            case "hover" -> HOVER;
            case "selected" -> SELECTED;
            case "disabled" -> DISABLED;
            case "open" -> OPEN;
            default -> 0;
        };
    }

    public static UiState of(String... flags) {
        if (flags == null || flags.length == 0) {
            return EMPTY;
        }
        int mask = 0;
        Set<String> extra = null;
        for (String flag : flags) {
            if (flag == null || flag.isBlank()) {
                continue;
            }
            int bit = bitFor(flag);
            if (bit != 0) {
                mask |= bit;
            } else {
                if (extra == null) {
                    extra = new LinkedHashSet<>();
                }
                extra.add(flag);
            }
        }
        if (extra == null) {
            return CANONICAL[mask];
        }
        return new UiState(mask, Collections.unmodifiableSet(extra));
    }

    public UiState with(String flag) {
        if (flag == null || flag.isBlank()) {
            return this;
        }
        int bit = bitFor(flag);
        if (bit != 0) {
            int next = mask | bit;
            if (next == mask) {
                return this;
            }
            return extra == null ? CANONICAL[next] : new UiState(next, extra);
        }
        if (extra != null && extra.contains(flag)) {
            return this;
        }
        Set<String> next = extra == null ? new LinkedHashSet<>() : new LinkedHashSet<>(extra);
        next.add(flag);
        return new UiState(mask, Collections.unmodifiableSet(next));
    }

    public boolean has(String flag) {
        int bit = bitFor(flag);
        if (bit != 0) {
            return (mask & bit) != 0;
        }
        return extra != null && extra.contains(flag);
    }

    public Set<String> flags() {
        if (flagsView == null) {
            if (mask == 0 && extra == null) {
                flagsView = Set.of();
            } else {
                Set<String> flags = new LinkedHashSet<>();
                if ((mask & HOVER) != 0) {
                    flags.add("hover");
                }
                if ((mask & SELECTED) != 0) {
                    flags.add("selected");
                }
                if ((mask & DISABLED) != 0) {
                    flags.add("disabled");
                }
                if ((mask & OPEN) != 0) {
                    flags.add("open");
                }
                if (extra != null) {
                    flags.addAll(extra);
                }
                flagsView = Collections.unmodifiableSet(flags);
            }
        }
        return flagsView;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof UiState state
                && mask == state.mask
                && Objects.equals(extra, state.extra));
    }

    @Override
    public int hashCode() {
        return hash;
    }
}
