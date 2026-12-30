package goblinbob.mobends.core.vanilla;

import goblinbob.mobends.core.Core;

import javax.annotation.Nullable;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;

/**
 * The names vanilla's fields have in production, for those a model definition's {@code field} can reach
 * but no accessor reads ({@link VanillaEntityFields}): booleans, objects a path goes through, and what
 * those hold. Generated with the accessors, into {@code vanilla_fields.txt}, and read when first needed.
 */
public final class VanillaFieldNames
{

    private static Map<String, String> names;

    private VanillaFieldNames()
    {
    }

    /** The production name of the field {@code name} declared by {@code owner} (a binary class name), or null when it's not a known one. */
    @Nullable
    public static synchronized String get(String owner, String name)
    {
        if (names == null)
        {
            names = read();
        }
        return names.get(owner + '#' + name);
    }

    private static Map<String, String> read()
    {
        Map<String, String> names = new HashMap<>();
        try (InputStream stream = VanillaFieldNames.class.getResourceAsStream("vanilla_fields.txt"))
        {
            if (stream == null)
            {
                throw new IOException("vanilla_fields.txt is missing");
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            String owner = null;
            for (String line = reader.readLine(); line != null; line = reader.readLine())
            {
                if (line.startsWith("\t"))
                {
                    int space = line.indexOf(' ');
                    names.put(owner + '#' + line.substring(1, space), line.substring(space + 1));
                }
                else if (!line.startsWith("#"))
                {
                    owner = line;
                }
            }
        }
        catch (IOException e)
        {
            Core.LOG.log(Level.WARNING, "Couldn't read the names of vanilla's fields: a model definition's 'field' may not find them.", e);
        }
        return names;
    }

}
