package goblinbob.mobends.core.util;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.annotations.JsonAdapter;
import com.google.gson.annotations.SerializedName;

import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds the keys of a file that nothing reads. Animators refuse them, but type files, extension
 * files, model definitions and clips are read by Gson as they are, which skips a key it has no field
 * for: a file can so use a key that an older version of the mod doesn't know. A misspelt one is
 * skipped too, so whoever reads such a file says which it skipped.
 */
public final class UnknownKeys
{

    private UnknownKeys()
    {
    }

    /**
     * The path of every key in {@code json} that Gson skips when it reads {@code json} into
     * {@code type}, such as {@code animtor} or {@code bones[0].vanilla.prat}, in the file's order.
     * {@code @comment} is always fine.
     *
     * @param alsoTaken keys of the outermost object that are read some other way
     * @param checked   classes with a reader of their own, which checks their keys (besides those
     *                  that name theirs with {@link JsonAdapter})
     */
    public static List<String> find(JsonObject json, Class<?> type, Collection<String> alsoTaken, Set<Class<?>> checked)
    {
        List<String> found = new ArrayList<>();
        findInObject(json, type, "", alsoTaken, checked, found);
        return found;
    }

    private static void find(JsonElement json, Type type, String path, Set<Class<?>> checked, List<String> found)
    {
        if (json.isJsonArray())
        {
            Type element = elementType(type);
            if (element != null)
            {
                int index = 0;
                for (JsonElement item : json.getAsJsonArray())
                {
                    find(item, element, path + "[" + index++ + "]", checked, found);
                }
            }
        }
        else if (json.isJsonObject())
        {
            if (type instanceof ParameterizedType && Map.class.isAssignableFrom(rawType(type)))
            {
                // Its keys are names of the author's.
                Type value = ((ParameterizedType) type).getActualTypeArguments()[1];
                for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet())
                {
                    find(entry.getValue(), value, path + "." + entry.getKey(), checked, found);
                }
            }
            else if (type instanceof Class<?>)
            {
                findInObject(json.getAsJsonObject(), (Class<?>) type, path + ".", null, checked, found);
            }
        }
    }

    private static void findInObject(JsonObject json, Class<?> type, String prefix, Collection<String> alsoTaken, Set<Class<?>> checked, List<String> found)
    {
        // What Gson keeps as JSON is read by something else.
        if (JsonElement.class.isAssignableFrom(type) || type.isAnnotationPresent(JsonAdapter.class) || checked.contains(type))
        {
            return;
        }
        Map<String, Field> fields = fields(type);
        for (Map.Entry<String, JsonElement> entry : json.entrySet())
        {
            String key = entry.getKey();
            if ("@comment".equals(key) || alsoTaken != null && alsoTaken.contains(key))
            {
                continue;
            }
            Field field = fields.get(key);
            if (field == null)
            {
                found.add(prefix + key);
            }
            else
            {
                find(entry.getValue(), field.getGenericType(), prefix + key, checked, found);
            }
        }
    }

    /** The fields Gson reads into {@code type}, by their name in JSON. */
    private static Map<String, Field> fields(Class<?> type)
    {
        Map<String, Field> fields = new HashMap<>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass())
        {
            for (Field field : c.getDeclaredFields())
            {
                int modifiers = field.getModifiers();
                if (!Modifier.isStatic(modifiers) && !Modifier.isTransient(modifiers) && !field.isSynthetic())
                {
                    SerializedName name = field.getAnnotation(SerializedName.class);
                    fields.put(name == null ? field.getName() : name.value(), field);
                }
            }
        }
        return fields;
    }

    /** What a list or an array of {@code type} holds; null if it is neither. */
    private static Type elementType(Type type)
    {
        if (type instanceof GenericArrayType)
        {
            return ((GenericArrayType) type).getGenericComponentType();
        }
        if (type instanceof ParameterizedType && Collection.class.isAssignableFrom(rawType(type)))
        {
            return ((ParameterizedType) type).getActualTypeArguments()[0];
        }
        return type instanceof Class<?> ? ((Class<?>) type).getComponentType() : null;
    }

    private static Class<?> rawType(Type type)
    {
        return (Class<?>) ((ParameterizedType) type).getRawType();
    }

}
