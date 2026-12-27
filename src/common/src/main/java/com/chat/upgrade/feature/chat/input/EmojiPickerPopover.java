package com.chat.upgrade.feature.chat.input;

import com.chat.upgrade.ui.layout.UiBounds;
import com.chat.upgrade.api.mc.input.McInput;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.feature.emoji.EmojiCatalog;
import com.chat.upgrade.feature.emoji.TwikooOwoRegistry;
import com.chat.upgrade.ui.api.UiMotion;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.layout.UiLayoutBox;
import com.chat.upgrade.ui.api.UiRuntime;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceRuntime;
import com.chat.upgrade.feature.chat.surface.ChatAppearanceSnapshot;
import com.chat.upgrade.feature.chat.surface.ChatSurfaceController;

import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.text.McFont;
import com.chat.upgrade.api.mc.input.McMouseEvent;
import com.chat.upgrade.api.mc.client.McI18n;

public final class EmojiPickerPopover {
    boolean visible;
    public double gridScrollY;
    public double groupScrollX;
    @Nullable String selectedGroupId;
    @Nullable public EmojiCatalog.Item hoveredItem;
    String searchQuery = "";
    final List<String> recentTokens = new ArrayList<>();
    @Nullable public ClickResult lastClickResult;

    public String searchQuery() {
        return searchQuery;
    }

    public void setSearchQuery(@Nullable String query) {
        String normalized = query == null ? "" : query.trim();
        if (!normalized.equals(searchQuery)) {
            searchQuery = normalized;
            gridScrollY = 0.0D;
            groupScrollX = 0.0D;
        }
    }

    public void clearSearch() {
        setSearchQuery("");
    }

    public boolean isSearchFocused(
            double mouseX,
            double mouseY,
            int screenWidth,
            int screenHeight,
            int anchorX,
            int anchorY,
            int anchorWidth) {
        return UiRuntime.hitTest(
                UiDocuments.EMOJI_PICKER,
                null,
                font(),
                screenWidth,
                screenHeight,
                (int) Math.round(mouseX),
                (int) Math.round(mouseY),
                "search",
                runtimeVariables(anchorX, anchorY, anchorWidth),
                variables(screenWidth, screenHeight, anchorX, anchorY, anchorWidth));
    }

    public UiBounds searchBounds(
            int screenWidth,
            int screenHeight,
            int anchorX,
            int anchorY,
            int anchorWidth) {
        UiLayoutBox box = UiRuntime.boundsOf(
                UiDocuments.EMOJI_PICKER,
                null,
                font(),
                screenWidth,
                screenHeight,
                "search",
                runtimeVariables(anchorX, anchorY, anchorWidth),
                variables(screenWidth, screenHeight, anchorX, anchorY, anchorWidth));
        return box == null ? UiBounds.ofSize(0, 0, 0, 0) : box.toBounds();
    }

    public Map<String, String> runtimeVariables(int anchorX, int anchorY, int anchorWidth) {
        ChatAppearanceSnapshot appearance = ChatAppearanceRuntime.current();
        int scalePercent = Math.clamp(appearance.contextMenu().scalePercent(), 75, 150);
        Map<String, String> variables = new LinkedHashMap<>();
        variables.put("--emoji-scale", String.valueOf(scalePercent));
        variables.put("--emoji-radius", Math.max(0, appearance.cornerRadius()) + "px");
        variables.put("--emoji-border-width", Math.max(0, appearance.contextMenu().borderWidth()) + "px");
        variables.put("--emoji-anchor-x", String.valueOf(anchorX));
        variables.put("--emoji-anchor-y", String.valueOf(anchorY));
        variables.put("--emoji-anchor-width", String.valueOf(anchorWidth));
        variables.put("--emoji-group-scroll", String.valueOf(groupScrollX));
        variables.put("--emoji-grid-scroll", String.valueOf(gridScrollY));
        return variables;
    }

    public Map<String, Object> variables(
            int screenWidth,
            int screenHeight,
            int anchorX,
            int anchorY,
            int anchorWidth) {
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("picker", this);
        variables.put("screenWidth", screenWidth);
        variables.put("screenHeight", screenHeight);
        variables.put("anchorX", anchorX);
        variables.put("anchorY", anchorY);
        variables.put("anchorWidth", anchorWidth);
        return variables;
    }

    public void remember(EmojiCatalog.Item item) {
        if (item == null || item.token().isBlank()) {
            return;
        }
        recentTokens.remove(item.token());
        recentTokens.addFirst(item.token());
        while (recentTokens.size() > 24) {
            recentTokens.removeLast();
        }
    }

    public record ClickResult(boolean handled, boolean close, @Nullable String insertionText) {
        public static ClickResult unhandled() {
            return new ClickResult(false, false, null);
        }

        public static ClickResult outside() {
            return new ClickResult(false, true, null);
        }

        public static ClickResult consumed() {
            return new ClickResult(true, false, null);
        }

        public static ClickResult insert(String insertionText) {
            return new ClickResult(true, true, insertionText);
        }
    }

    public boolean isVisible() {
        return visible;
    }

    public void toggle() {
        if (visible) {
            close();
        } else {
            open();
        }
    }

    public void open() {
        visible = true;
        UiMotion.begin(UiMotion.EMOJI_PICKER);
        TwikooOwoRegistry.refreshIfExpired();
    }

    public void close() {
        visible = false;
        UiMotion.end(UiMotion.EMOJI_PICKER);
        hoveredItem = null;
    }

    public ClickResult mouseClicked(
            McMouseEvent event,
            int screenWidth,
            int screenHeight,
            int anchorX,
            int anchorY,
            int anchorWidth) {
        if (!visible || event.button() != McInput.MOUSE_BUTTON_LEFT) {
            return ClickResult.unhandled();
        }
        if (UiMotion.isEntering(UiMotion.EMOJI_PICKER)) {
            return ClickResult.consumed();
        }
        lastClickResult = null;
        UiRuntime.dispatchPointer(
                UiDocuments.EMOJI_PICKER,
                null,
                font(),
                screenWidth,
                screenHeight,
                (int) Math.round(event.x()),
                (int) Math.round(event.y()),
                event.button(),
                runtimeVariables(anchorX, anchorY, anchorWidth),
                variables(screenWidth, screenHeight, anchorX, anchorY, anchorWidth));
        return lastClickResult == null ? ClickResult.outside() : lastClickResult;
    }

    public boolean mouseScrolled(
            double mouseX,
            double mouseY,
            double scrollY,
            int screenWidth,
            int screenHeight,
            int anchorX,
            int anchorY,
            int anchorWidth) {
        if (!visible) {
            return false;
        }
        return UiRuntime.dispatchScroll(
                UiDocuments.EMOJI_PICKER,
                null,
                font(),
                screenWidth,
                screenHeight,
                (int) Math.round(mouseX),
                (int) Math.round(mouseY),
                scrollY,
                runtimeVariables(anchorX, anchorY, anchorWidth),
                variables(screenWidth, screenHeight, anchorX, anchorY, anchorWidth));
    }

    public void setClickResult(ClickResult result) {
        lastClickResult = result;
    }

    public void selectGroup(String groupId) {
        searchQuery = "";
        selectedGroupId = groupId;
        gridScrollY = 0.0D;
        lastClickResult = ClickResult.consumed();
    }

    public void chooseItem(EmojiCatalog.Item item) {
        if (item == null) {
            lastClickResult = ClickResult.consumed();
            return;
        }
        remember(item);
        lastClickResult = ClickResult.insert("[:" + item.token() + "]");
    }

    public void scrollGroups(double scrollY, float viewportWidth) {
        UiLayoutBox step = UiRuntime.boundsOfExpanded(
                UiDocuments.EMOJI_PICKER,
                null,
                font(),
                0,
                0,
                "tab-step",
                runtimeVariables(0, 0, 0),
                variables(0, 0, 0, 0, 0));
        UiLayoutBox content = UiRuntime.boundsOfExpanded(
                UiDocuments.EMOJI_PICKER,
                null,
                font(),
                0,
                0,
                "tabs-content",
                runtimeVariables(0, 0, 0),
                variables(0, 0, 0, 0, 0));
        double stepHeight = step == null ? 0.0D : step.height();
        double contentWidth = content == null ? 0.0D : content.width();
        double maxScroll = Math.max(0.0D, contentWidth - viewportWidth);
        groupScrollX = clamp(groupScrollX - scrollY * stepHeight, 0.0D, maxScroll);
    }

    public void scrollGrid(double scrollY, float viewportWidth, float viewportHeight) {
        UiLayoutBox step = UiRuntime.boundsOfExpanded(
                UiDocuments.EMOJI_PICKER,
                null,
                font(),
                0,
                0,
                "grid-step",
                runtimeVariables(0, 0, 0),
                variables(0, 0, 0, 0, 0));
        UiLayoutBox content = UiRuntime.boundsOfExpanded(
                UiDocuments.EMOJI_PICKER,
                null,
                font(),
                0,
                0,
                "grid-content",
                runtimeVariables(0, 0, 0),
                variables(0, 0, 0, 0, 0));
        double stepHeight = step == null ? 0.0D : step.height();
        double contentHeight = content == null ? 0.0D : content.height();
        double maxScroll = Math.max(0.0D, contentHeight - viewportHeight);
        gridScrollY = clamp(gridScrollY - scrollY * stepHeight, 0.0D, maxScroll);
    }

    public EmojiCatalog.Group selectedGroup(EmojiCatalog catalog) {
        List<EmojiCatalog.Group> groups = displayGroups(catalog);
        if (groups.isEmpty()) {
            return new EmojiCatalog.Group("empty", "empty", List.of());
        }
        if (selectedGroupId != null) {
            for (EmojiCatalog.Group group : groups) {
                if (selectedGroupId.equals(group.id())) {
                    return group;
                }
            }
        }
        EmojiCatalog.Group first = groups.getFirst();
        selectedGroupId = first.id();
        return first;
    }

    public List<EmojiCatalog.Group> displayGroups(EmojiCatalog catalog) {
        List<EmojiCatalog.Item> allItems = catalog.groups().stream()
                .flatMap(group -> group.items().stream())
                .toList();
        if (!searchQuery.isBlank()) {
            String query = searchQuery.toLowerCase(Locale.ROOT);
            List<EmojiCatalog.Item> matches = allItems.stream()
                    .filter(item -> item.token().toLowerCase(Locale.ROOT).contains(query))
                    .toList();
            return List.of(new EmojiCatalog.Group(
                    "search",
                    McI18n.get("chatupgrade.emoji.picker.search"),
                    matches));
        }
        List<EmojiCatalog.Group> groups = new ArrayList<>();
        if (!recentTokens.isEmpty()) {
            List<EmojiCatalog.Item> recent = recentTokens.stream()
                    .map(catalog::itemByToken)
                    .filter(Objects::nonNull)
                    .toList();
            if (!recent.isEmpty()) {
                groups.add(new EmojiCatalog.Group(
                        "recent",
                        McI18n.get("chatupgrade.emoji.picker.recent"),
                        recent));
            }
        }
        groups.addAll(catalog.groups());
        return List.copyOf(groups);
    }

    public double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static McFont font() {
        McClient minecraft = McClient.getInstance();
        return minecraft == null ? null : minecraft.font();
    }

}
