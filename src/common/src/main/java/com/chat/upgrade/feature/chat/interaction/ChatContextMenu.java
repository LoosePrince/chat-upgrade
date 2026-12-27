package com.chat.upgrade.feature.chat.interaction;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.chat.upgrade.api.mc.input.McInput;
import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.feature.media.model.RichAttachment;
import com.chat.upgrade.feature.ui.UiDocuments;
import com.chat.upgrade.ui.api.UiRuntime;
import com.chat.upgrade.feature.chat.state.RichChatMessage;
import com.chat.upgrade.ui.api.UiMotion;

import com.chat.upgrade.api.mc.text.McFont;

public final class ChatContextMenu {
    public record Selection(RichChatMessage message, ChatAction action, @Nullable RichAttachment attachment) {
        public Selection {
            if (message == null || action == null) {
                throw new IllegalArgumentException("message and action must not be null");
            }
        }
    }

    public record ClickResult(boolean handled, @Nullable Selection selection) {
        public static ClickResult ignored() {
            return new ClickResult(false, null);
        }

        public static ClickResult consumed() {
            return new ClickResult(true, null);
        }
    }

    private RichChatMessage message;
    private @Nullable RichAttachment attachment;
    private List<ChatMessageActionCatalog.Item> items = List.of();
    private int anchorX;
    private int anchorY;
    private @Nullable Selection pendingSelection;

    public boolean isOpen() {
        return message != null && !items.isEmpty();
    }

    public List<ChatMessageActionCatalog.Item> items() {
        return items;
    }

    public int anchorX() {
        return anchorX;
    }

    public int anchorY() {
        return anchorY;
    }

    public Map<String, String> runtimeVariables() {
        Map<String, String> variables = new LinkedHashMap<>();
        variables.put("--anchor-x", String.valueOf(anchorX));
        variables.put("--anchor-y", String.valueOf(anchorY));
        return variables;
    }

    public boolean open(ChatGestureTarget target, int pointerX, int pointerY) {
        if (target == null) {
            close();
            return false;
        }
        RichAttachment targetAttachment = target.hitBox() == null ? null : target.hitBox().attachment();
        return open(target.message(), targetAttachment, pointerX, pointerY);
    }

    public boolean open(RichChatMessage nextMessage, int pointerX, int pointerY) {
        return open(nextMessage, null, pointerX, pointerY);
    }

    private boolean open(
            RichChatMessage nextMessage,
            @Nullable RichAttachment nextAttachment,
            int pointerX,
            int pointerY) {
        List<ChatMessageActionCatalog.Item> nextItems = ChatMessageActionCatalog.actionsFor(
                nextMessage,
                nextAttachment);
        if (nextItems.isEmpty()) {
            close();
            return false;
        }
        message = nextMessage;
        attachment = nextAttachment;
        items = nextItems;
        anchorX = pointerX;
        anchorY = pointerY;
        pendingSelection = null;
        UiMotion.begin(UiMotion.CONTEXT_MENU);
        return true;
    }

    public void select(int index) {
        if (message == null || index < 0 || index >= items.size()) {
            close();
            return;
        }
        pendingSelection = new Selection(message, items.get(index).action(), attachment);
        close();
    }

    public void close() {
        message = null;
        UiMotion.end(UiMotion.CONTEXT_MENU);
        attachment = null;
        items = List.of();
    }

    public ClickResult mouseClicked(
            double mouseX,
            double mouseY,
            int button,
            McFont font,
            int screenWidth,
            int screenHeight) {
        if (!isOpen() || button != McInput.MOUSE_BUTTON_LEFT) {
            return ClickResult.ignored();
        }
        if (UiMotion.isEntering(UiMotion.CONTEXT_MENU)) {
            return ClickResult.consumed();
        }
        pendingSelection = null;
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("menu", this);
        variables.put("mouseX", (int) Math.round(mouseX));
        variables.put("mouseY", (int) Math.round(mouseY));
        variables.put("screenWidth", screenWidth);
        variables.put("screenHeight", screenHeight);
        boolean handled = UiRuntime.dispatchPointer(
                UiDocuments.CHAT_CONTEXT_MENU,
                null,
                font,
                screenWidth,
                screenHeight,
                (int) Math.round(mouseX),
                (int) Math.round(mouseY),
                button,
                runtimeVariables(),
                variables);
        if (!handled) {
            close();
            return ClickResult.consumed();
        }
        Selection selection = pendingSelection;
        return new ClickResult(true, selection);
    }
}
