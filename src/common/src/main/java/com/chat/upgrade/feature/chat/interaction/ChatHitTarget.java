package com.chat.upgrade.feature.chat.interaction;

import java.util.Objects;

import com.chat.upgrade.feature.media.model.RichAttachment;
import com.chat.upgrade.api.mc.text.McStyle;

public sealed interface ChatHitTarget {
    record StyledText(McStyle style) implements ChatHitTarget {
        public StyledText {
            style = Objects.requireNonNull(style, "style");
        }
    }

    record Attachment(RichAttachment attachment) implements ChatHitTarget {
        public Attachment {
            attachment = Objects.requireNonNull(attachment, "attachment");
        }
    }

    record Emoji(RichAttachment attachment) implements ChatHitTarget {
        public Emoji {
            attachment = Objects.requireNonNull(attachment, "attachment");
        }
    }
}
