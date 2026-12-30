package goblinbob.mobends.core.util;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import goblinbob.mobends.MoBends;
import goblinbob.mobends.core.client.PackTrust;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

/**
 * Reads JSON resources for animation through the game's resource manager, so resource packs can
 * replace them, as far as the server allows ({@link PackTrust#open}). Callers cache what they read.
 */
public final class GsonResources {
    /** How many of a file's unknown keys are listed in the log. */
    private static final int MAX_KEYS_SHOWN = 10;

    private GsonResources() {
    }

    /**
     * @throws IOException when the resource is missing, or isn't what {@code classOfT} expects
     *                     (the parse error is the cause)
     */
    public static <T> T read(ResourceLocation location, Gson gson, Class<T> classOfT) throws IOException {
        try (InputStream stream = PackTrust.open(location)) {
            T resource = gson.fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), classOfT);
            if (resource == null) {
                throw new IOException(location + " is empty");
            }
            return resource;
        } catch (JsonParseException | IllegalStateException e) {
            throw new IOException(location + ": " + e.getMessage(), e);
        }
    }

    /**
     * Like {@link #read(ResourceLocation, Gson, Class)}, for a file that carries a
     * {@code formatVersion} (see {@link FormatVersion}). Its unknown keys are logged.
     *
     * @param what the kind of file, for messages
     */
    public static <T> T read(ResourceLocation location, Gson gson, Class<T> classOfT, String what, int formatVersion) throws IOException {
        JsonElement json = read(location, gson, JsonElement.class);
        try {
            T resource = gson.fromJson(FormatVersion.check(json, what, formatVersion), classOfT);
            warnAboutUnknownKeys(what, location, UnknownKeys.find(json.getAsJsonObject(), classOfT, Collections.emptySet(), Collections.emptySet()));
            return resource;
        } catch (JsonParseException | IllegalStateException e) {
            throw new IOException(location + ": " + e.getMessage(), e);
        }
    }

    /**
     * Says in the log which keys of a file were skipped, if any: most likely misspelt ones.
     *
     * @param what   the kind of file ("type file", "clip", ...)
     * @param source the file
     * @param keys   the paths of the keys (see {@link UnknownKeys})
     */
    public static void warnAboutUnknownKeys(String what, Object source, List<String> keys) {
        if (keys.isEmpty()) {
            return;
        }
        String shown = String.join(", ", keys.subList(0, Math.min(keys.size(), MAX_KEYS_SHOWN)));
        int more = keys.size() - MAX_KEYS_SHOWN;
        MoBends.LOGGER.warn("Mo' Bends: ignoring unknown keys in the {} {}: {}{}", what, source, shown, more > 0 ? " and " + more + " more" : "");
    }
}
