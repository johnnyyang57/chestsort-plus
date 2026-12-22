package com.uravgcode.chestsortplus.update;

import com.google.gson.JsonParser;
import com.uravgcode.chestsortplus.ChestSortPlus;
import com.uravgcode.chestsortplus.PluginInfo;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.apache.maven.artifact.versioning.ComparableVersion;
import org.jspecify.annotations.NullMarked;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@NullMarked
public final class UpdateChecker {
    private static final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build();

    private static final HttpRequest httpRequest = HttpRequest.newBuilder()
        .uri(URI.create("https://api.github.com/repos/UrAvgCode/chestsort-plus/releases/latest"))
        .timeout(Duration.ofSeconds(5))
        .header("Accept", "application/vnd.github+json")
        .GET()
        .build();

    private UpdateChecker() {
    }

    private static CompletableFuture<ComparableVersion> fetchLatestVersion() {
        return httpClient.sendAsync(httpRequest, HttpResponse.BodyHandlers.ofString())
            .thenApply(response -> {
                if (response.statusCode() != 200) throw new IllegalStateException("http status: " + response.statusCode());
                final var json = JsonParser.parseString(response.body()).getAsJsonObject();
                final var tagName = json.get("tag_name").getAsString();
                return new ComparableVersion(tagName);
            });
    }

    public static void checkForUpdate(ComponentLogger logger) {
        final var version = new ComparableVersion(PluginInfo.VERSION);
        fetchLatestVersion().thenAccept(latestVersion -> {
            if (latestVersion.compareTo(version) > 0) {
                logger.info(ChestSortPlus.instance().language().component(
                    "command.update-available", "version", latestVersion.toString()));
            }
        });
    }

    public static void sendVersionInfo(Audience audience) {
        final var language = ChestSortPlus.instance().language();
        audience.sendMessage(language.component("command.version.checking"));

        fetchLatestVersion().thenAccept(latestVersion -> {
                audience.sendMessage(language.component(
                    "command.version.current", "version", PluginInfo.VERSION));

                final var version = new ComparableVersion(PluginInfo.VERSION);
                final var comparison = latestVersion.compareTo(version);
                if (comparison == 0) {
                    audience.sendMessage(language.component("command.version.latest"));
                } else if (comparison > 0) {
                    audience.sendMessage(language.component(
                        "command.version.latest-label", "version", latestVersion.toString()));
                    audience.sendMessage(language.component("command.version.download-label")
                        .append(language.component("command.version.download-github")
                            .clickEvent(ClickEvent.openUrl("https://github.com/UrAvgCode/chestsort-plus/releases")))
                        .append(language.component("command.version.download-modrinth")
                            .clickEvent(ClickEvent.openUrl("https://modrinth.com/plugin/chestsort-plus")))
                        .append(language.component("command.version.download-hangar")
                            .clickEvent(ClickEvent.openUrl("https://hangar.papermc.io/UrAvgCode/chestsort"))));
                } else {
                    audience.sendMessage(language.component(
                        "command.version.latest-label", "version", latestVersion.toString()));
                    audience.sendMessage(language.component("command.version.newer"));
                }
            })
            .exceptionally(_ -> {
                audience.sendMessage(language.component(
                    "command.version.current", "version", PluginInfo.VERSION));
                audience.sendMessage(language.component("command.version.failed"));
                return null;
            });
    }
}
