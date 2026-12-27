package com.chat.upgrade.bootstrap;

import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.text.McText;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.Screen;

import org.jetbrains.annotations.Nullable;

/**
 * Version-specific access to {@link Minecraft} GUI/HUD APIs (26.1 vs 26.2 Gui/Hud split).
 */
public final class MinecraftGuiBridge {
    private MinecraftGuiBridge() {
    }

    public static boolean hasGui(@Nullable Minecraft minecraft) {
        return minecraft != null && minecraft.gui != null;
    }

    public static @Nullable ChatComponent chat(@Nullable com.chat.upgrade.api.mc.client.McClient client) {
        return client == null ? null : chat(client.unwrap());
    }

    public static @Nullable ChatComponent chat(@Nullable Minecraft minecraft) {
        if (minecraft == null || minecraft.gui == null) {
            return null;
        }
        //? if >=26.2 {
        return minecraft.gui.hud == null ? null : minecraft.gui.hud.getChat();
        //? } else {
        /* return minecraft.gui.getChat(); */
        //? }
    }

    public static void addClientSystemMessage(@Nullable com.chat.upgrade.api.mc.client.McClient client,
            @Nullable com.chat.upgrade.api.mc.text.McText text) {
        ChatComponent chat = chat(client);
        if (chat != null && text != null) {
            chat.addClientSystemMessage(text.unwrap());
        }
    }

    public static void addServerSystemMessage(@Nullable com.chat.upgrade.api.mc.client.McClient client,
            @Nullable com.chat.upgrade.api.mc.text.McText text) {
        ChatComponent chat = chat(client);
        if (chat != null && text != null) {
            chat.addServerSystemMessage(text.unwrap());
        }
    }

    public static int guiTicks(@Nullable com.chat.upgrade.api.mc.client.McClient client) {
        return guiTicks(client == null ? null : client.unwrap());
    }

    public static int guiTicks(@Nullable Minecraft minecraft) {
        if (minecraft == null || minecraft.gui == null) {
            return 0;
        }
        //? if >=26.2 {
        return minecraft.gui.hud == null ? 0 : minecraft.gui.hud.getGuiTicks();
        //? } else {
        /* return minecraft.gui.getGuiTicks(); */
        //? }
    }

    public static void setScreen(@Nullable com.chat.upgrade.api.mc.client.McClient client, @Nullable Screen screen) {
        setScreen(client == null ? null : client.unwrap(), screen);
    }

    public static void setScreen(@Nullable Minecraft minecraft, @Nullable Screen screen) {
        if (minecraft == null || minecraft.gui == null) {
            return;
        }
        //? if >=26.2 {
        minecraft.gui.setScreen(screen);
        //? } else {
        /* minecraft.setScreen(screen); */
        //? }
    }

    public static @Nullable Screen currentScreen(@Nullable com.chat.upgrade.api.mc.client.McClient client) {
        return currentScreen(client == null ? null : client.unwrap());
    }

    public static @Nullable Screen currentScreen(@Nullable Minecraft minecraft) {
        if (minecraft == null || minecraft.gui == null) {
            return null;
        }
        //? if >=26.2 {
        return minecraft.gui.screen();
        //? } else {
        /* return minecraft.screen; */
        //? }
    }

    public static boolean isCurrentScreen(@Nullable com.chat.upgrade.api.mc.client.McClient client, Screen screen) {
        return isCurrentScreen(client == null ? null : client.unwrap(), screen);
    }

    public static boolean isCurrentScreen(@Nullable Minecraft minecraft, Screen screen) {
        return currentScreen(minecraft) == screen;
    }

    public static boolean showRestrictedPrompt(ChatComponent.DisplayMode displayMode) {
        //? if >=26.4 {
        return displayMode.restrictedPrompt != null;
        //? } else {
        /* return displayMode.showRestrictedPrompt; */
        //? }
    }
}
