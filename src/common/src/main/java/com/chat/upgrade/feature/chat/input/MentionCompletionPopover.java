package com.chat.upgrade.feature.chat.input;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;
import com.chat.upgrade.api.mc.input.McInput;

import com.chat.upgrade.ui.api.UiMotion;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRuntime;

import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.client.McEditBox;
import com.chat.upgrade.api.mc.input.McKeyEvent;
import com.chat.upgrade.api.mc.input.McMouseEvent;
import com.chat.upgrade.api.mc.client.McClientConnection;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.client.McWindow;
import com.chat.upgrade.api.mc.client.McPlayerInfo;

/** Contextual player-id completion for the mention token surrounding the input cursor. */
public final class MentionCompletionPopover {
    public static final int MAX_CANDIDATES = 6;
    private static final long ONLINE_PLAYER_CACHE_MS = 250L;

    public List<String> candidates = List.of();
    private List<String> onlinePlayerNames = List.of();
    private @Nullable McClientConnection onlinePlayerConnection;
    private long onlinePlayerCacheExpiresAt;
    @Nullable public Query query;
    public int selectedIndex;

    public boolean isVisible() {
        return query != null && !candidates.isEmpty();
    }

    public void close() {
        UiMotion.end(UiMotion.MENTION_COMPLETION);
        query = null;
        candidates = List.of();
        selectedIndex = 0;
    }

    public void refresh(McClient minecraft, McEditBox input) {
        if (minecraft == null || input == null || !input.isFocused() || minecraft.level() == null) {
            close();
            return;
        }
        Query nextQuery = queryAtCursor(input.getValue(), input.getCursorPosition());
        if (nextQuery == null) {
            close();
            return;
        }
        String selectedName = selectedCandidate();
        boolean wasVisible = isVisible();
        List<String> nextCandidates = candidates(minecraft, nextQuery.fragment());
        query = nextQuery;
        candidates = nextCandidates;
        if (candidates.isEmpty()) {
            selectedIndex = 0;
            return;
        }
        int retainedIndex = selectedName == null ? -1 : indexOfIgnoreCase(candidates, selectedName);
        selectedIndex = retainedIndex >= 0
                ? retainedIndex
                : Math.clamp(selectedIndex, 0, candidates.size() - 1);
        if (!wasVisible) {
            UiMotion.begin(UiMotion.MENTION_COMPLETION);
        }
    }

    public boolean keyPressed(McKeyEvent event, McEditBox input) {
        if (!isVisible() || event == null || input == null) {
            return false;
        }
        return switch (event.key()) {
            case McInput.KEY_UP -> {
                selectedIndex = Math.floorMod(selectedIndex - 1, candidates.size());
                yield true;
            }
            case McInput.KEY_DOWN -> {
                selectedIndex = Math.floorMod(selectedIndex + 1, candidates.size());
                yield true;
            }
            case McInput.KEY_TAB, McInput.KEY_RETURN, McInput.KEY_NUMPADENTER -> {
                applySelection(input, selectedIndex);
                yield true;
            }
            case McInput.KEY_ESCAPE -> {
                close();
                yield true;
            }
            default -> false;
        };
    }

    public boolean mouseClicked(McMouseEvent event, McEditBox input) {
        if (!isVisible() || event == null || event.button() != McInput.MOUSE_BUTTON_LEFT || input == null) {
            return false;
        }
        McClient minecraft = McClient.getInstance();
        McFont font = minecraft == null ? null : minecraft.font();
        McWindow window = minecraft == null ? null : minecraft.window();
        if (font == null || window == null) {
            return false;
        }
        int mouseX = (int) Math.round(event.x());
        int mouseY = (int) Math.round(event.y());
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("popover", this);
        variables.put("input", input);
        variables.put("mouseX", mouseX);
        variables.put("mouseY", mouseY);
        return UiRuntime.dispatchPointer(
                UiDocuments.MENTION_COMPLETION,
                null,
                font,
                window.guiScaledWidth(),
                window.guiScaledHeight(),
                mouseX,
                mouseY,
                event.button(),
                runtimeVariables(font, input),
                variables);
    }

    public Map<String, String> runtimeVariables(McFont font, McEditBox input) {
        Map<String, String> variables = new LinkedHashMap<>();
        if (font == null || input == null) {
            return variables;
        }
        int prefixEnd = query == null ? 0 : Math.clamp(query.atIndex(), 0, input.getValue().length());
        String prefix = input.getValue().substring(0, prefixEnd);
        variables.put("--anchor-x", String.valueOf(input.getX() + font.width(prefix)));
        variables.put("--anchor-y", String.valueOf(input.getY()));
        return variables;
    }

    public void select(int index, McEditBox input) {
        applySelection(input, index);
    }

    private void applySelection(McEditBox input, int index) {
        if (query == null || index < 0 || index >= candidates.size()) {
            return;
        }
        String value = input.getValue();
        int start = Math.clamp(query.atIndex(), 0, value.length());
        int end = Math.clamp(query.cursorIndex(), start, value.length());
        String insertion = "@" + candidates.get(index) + " ";
        String next = value.substring(0, start) + insertion + value.substring(end);
        input.setValue(next);
        input.setCursorPosition(Math.min(next.length(), start + insertion.length()));
        close();
    }

    private @Nullable String selectedCandidate() {
        return selectedIndex >= 0 && selectedIndex < candidates.size() ? candidates.get(selectedIndex) : null;
    }

    List<String> candidates(McClient minecraft, String fragment) {
        String normalizedFragment = fragment.toLowerCase(Locale.ROOT);
        List<String> names = onlinePlayerNames(minecraft);
        Stream<String> startsWith = names.stream()
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(normalizedFragment));
        Stream<String> contains = names.stream()
                .filter(name -> !name.toLowerCase(Locale.ROOT).startsWith(normalizedFragment))
                .filter(name -> name.toLowerCase(Locale.ROOT).contains(normalizedFragment));
        return Stream.concat(startsWith, contains)
                .limit(MAX_CANDIDATES)
                .toList();
    }

    private List<String> onlinePlayerNames(McClient minecraft) {
        McClientConnection connection = minecraft.connection();
        long now = System.currentTimeMillis();
        if (connection == null) {
            onlinePlayerConnection = null;
            onlinePlayerNames = List.of();
            onlinePlayerCacheExpiresAt = now + ONLINE_PLAYER_CACHE_MS;
            return onlinePlayerNames;
        }
        if (connection == onlinePlayerConnection && now < onlinePlayerCacheExpiresAt) {
            return onlinePlayerNames;
        }
        Map<String, String> uniqueNames = new LinkedHashMap<>();
        for (McPlayerInfo playerInfo : connection.onlinePlayers()) {
            if (playerInfo == null) {
                continue;
            }
            String name = playerInfo.name();
            if (name != null && !name.isBlank()) {
                uniqueNames.putIfAbsent(name.toLowerCase(Locale.ROOT), name);
            }
        }
        onlinePlayerConnection = connection;
        onlinePlayerNames = uniqueNames.values().stream()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
        onlinePlayerCacheExpiresAt = now + ONLINE_PLAYER_CACHE_MS;
        return onlinePlayerNames;
    }

    private static @Nullable Query queryAtCursor(String value, int cursorIndex) {
        String safeValue = value == null ? "" : value;
        int cursor = Math.clamp(cursorIndex, 0, safeValue.length());
        for (int index = cursor - 1; index >= 0; index--) {
            char character = safeValue.charAt(index);
            if (character == '@') {
                return new Query(index, cursor, safeValue.substring(index + 1, cursor));
            }
            if (!isPlayerIdCharacter(character)) {
                return null;
            }
        }
        return null;
    }

    private static boolean isPlayerIdCharacter(char character) {
        return character == '_' || Character.isLetterOrDigit(character);
    }

    private static int indexOfIgnoreCase(List<String> values, String target) {
        for (int index = 0; index < values.size(); index++) {
            if (values.get(index).equalsIgnoreCase(target)) {
                return index;
            }
        }
        return -1;
    }

    public record Query(int atIndex, int cursorIndex, String fragment) {
    }
}