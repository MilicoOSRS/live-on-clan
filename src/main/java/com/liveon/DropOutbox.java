package com.liveon;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.*;
import net.runelite.client.util.Filepath;
import okhttp3.*;
import okio.Buffer;

/** Disk operations are invoked only from the delivery executor or OkHttp callbacks. */
final class DropOutbox
{
    private final Filepath directory;
    private final Gson gson;

    DropOutbox(Filepath directory, Gson gson) { this.directory = directory; this.gson = gson; }

    String save(Request initial, Request retry, String destination) throws IOException
    {
        Entry entry = new Entry();
        entry.id = UUID.randomUUID().toString();
        entry.url = initial.url().toString();
        entry.player = initial.header("X-Live-On-Player");
        entry.destination = destination;
        entry.eventId = initial.header("X-Live-On-Event");
        entry.initialImage = initial.header("X-Live-On-Image");
        entry.retryImage = retry.header("X-Live-On-Image");
        entry.body = body(initial);
        entry.retryBody = body(retry);
        entry.contentType = initial.body().contentType().toString();
        entry.retryContentType = retry.body().contentType().toString();
        write(entry);
        return entry.id;
    }

    private static String body(Request request) throws IOException
    {
        Buffer buffer = new Buffer();
        request.body().writeTo(buffer);
        return Base64.getEncoder().encodeToString(buffer.readByteArray());
    }

    private void write(Entry entry) throws IOException
    {
        directory.createDirectories();
        // Renamed only when complete, so a crash never leaves half a record to be read later.
        Filepath temporary = directory.joinSegment(entry.id + ".tmp");
        temporary.write(gson.toJson(entry).getBytes(StandardCharsets.UTF_8));
        temporary.moveTo(directory.joinSegment(entry.id + ".json"));
    }

    void complete(String id) throws IOException { if (id != null) directory.joinSegment(id + ".json").deleteIfExists(); }

    List<Entry> pending(HttpUrl base, String player) throws IOException
    {
        List<Entry> result = new ArrayList<>();
        if (!directory.isDirectory()) return result;
        try (Stream<Filepath> files = directory.walk(1))
        {
            for (Filepath file : files.filter(found -> found.getFileName().endsWith(".json")).collect(Collectors.toList()))
            {
                try (java.io.Reader reader = file.openReader())
                {
                    Entry entry = gson.fromJson(reader, Entry.class);
                    if (entry == null || !file.getFileName().equals(entry.id + ".json")
                        || entry.player == null || !entry.player.equalsIgnoreCase(player)) continue;
                    HttpUrl url = HttpUrl.parse(entry.url);
                    if (url == null || !url.scheme().equals(base.scheme()) || !url.host().equals(base.host())
                        || url.port() != base.port() || url.query() != null) continue;
                    boolean allowed = false;
                    for (String path : new String[] {"stats/drops", "stats/pbs", "notifications/discord", "notifications/bingo"})
                        allowed |= url.equals(base.newBuilder().addPathSegments(path).build());
                    if (allowed) { entry.request(false); entry.request(true); result.add(entry); }
                }
                catch (IOException | RuntimeException malformed) { /* Retain unreadable records for diagnosis. */ }
            }
        }
        return result;
    }

    static final class Entry
    {
        String id, url, player, destination, eventId, initialImage, retryImage,
            body, retryBody, contentType, retryContentType;
        Request request(boolean retry)
        {
            return new Request.Builder().url(url).header("X-Live-On-Player", player)
                .header("Authorization", "LiveOnPlayer " + player)
                .header("X-Live-On-Event", eventId == null ? "" : eventId)
                .header("X-Live-On-Image", (retry ? retryImage : initialImage) == null
                    ? "unknown" : (retry ? retryImage : initialImage))
                .post(RequestBody.create(MediaType.parse(retry ? retryContentType : contentType),
                    Base64.getDecoder().decode(retry ? retryBody : body))).build();
        }
    }
}
