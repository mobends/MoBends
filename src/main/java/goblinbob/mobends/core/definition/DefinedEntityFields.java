package goblinbob.mobends.core.definition;

import goblinbob.mobends.core.kumo.expr.ReflectedEntityFields;

import javax.annotation.Nullable;
import java.util.function.ToDoubleFunction;

/**
 * How a model definition's {@code field} reads the entity. Vanilla's fields are renamed in production,
 * so reflection wouldn't find them by their development names: an entity's numeric field is read through
 * its generated accessor, and any other vanilla field by reflection, under its production name. Anything
 * else (a mod's field, or any field in development) is found by the name it's asked for.
 */
public class DefinedEntityFields extends ReflectedEntityFields
{

    @Nullable
    @Override
    protected Step step(Class<?> type, String name)
    {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass())
        {
            ToDoubleFunction<Object> generated = DefinedFields.vanillaNumber(c, name);
            if (generated != null)
            {
                // Its declared type: a double or a long is a double to an animator, the others a number.
                return new Step(DefinedFields.vanillaNumberType(c, name), generated::applyAsDouble, generated);
            }
            String renamed = DefinedFields.vanillaName(c, name);
            if (renamed != null && declares(c, renamed))
            {
                return super.step(c, renamed);
            }
            if (declares(c, name))
            {
                return super.step(c, name);
            }
        }
        return null;
    }

    private static boolean declares(Class<?> type, String name)
    {
        try
        {
            type.getDeclaredField(name);
            return true;
        }
        catch (NoSuchFieldException | SecurityException e)
        {
            return false;
        }
    }

}
