package goblinbob.mobends.core.types;

import com.google.gson.JsonElement;

import java.util.List;
import java.util.Map;

/** LAB SHIM. Tests supply the files a resource manager would discover, in pack order. */
final class TypeFileDiscovery {
    record TypeFile(String source, JsonElement json, boolean trusted) {
    }

    static Map<String, List<TypeFile>> files = Map.of();

    static List<TypeFile> discover(String folder) {
        return files.getOrDefault(folder, List.of());
    }
}
