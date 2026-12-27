package com.chat.upgrade.feature.media.plugin;

@FunctionalInterface
public interface PluginDownloadProgress {
    PluginDownloadProgress NONE = (artifact, downloadedBytes, totalBytes) -> {
    };

    void update(String artifact, long downloadedBytes, long totalBytes);
}