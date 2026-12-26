package util;

import java.util.List;
import java.util.Map;
import java.util.Random;

/** Picks a picture from a "name → image URL" map; the map's "???" entry stands in for unknown names. */
public final class ImageLookup {
    private ImageLookup() {}

    /** The named picture, or a random one when {@code name} is blank. */
    public static String pick(Map<String, String> urls, String name) {
        if (name.isBlank()) {
            return List.copyOf(urls.values()).get(new Random().nextInt(urls.size()));
        }
        return urls.getOrDefault(name, urls.get("???"));
    }
}
