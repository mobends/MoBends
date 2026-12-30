package goblinbob.mobends.core.definition;

import goblinbob.mobends.core.kumo.expr.EntityFields;
import goblinbob.mobends.core.kumo.expr.Expression;
import goblinbob.mobends.core.vanilla.VanillaEntityFields;
import goblinbob.mobends.core.vanilla.VanillaFieldNames;
import goblinbob.mobends.core.vanilla.VanillaModelParts;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import org.junit.After;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Opcodes;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

/** How a model definition's {@code field} finds vanilla's fields, whose names are others in production. */
public class DefinedEntityFieldsTest
{

    /** Vanilla classes as production has them, and a mod's subclass, which isn't renamed. */
    private static class Mount
    {
        boolean field_2_b = true;
        int field_3_c = 7;
    }

    private static class Mob
    {
        Mount field_1_a = new Mount();
    }

    private static class ModdedMob extends Mob
    {
        boolean charging = true;
    }

    @After
    public void uninstall()
    {
        DefinedFields.install((owner, name) -> null, (owner, name) -> null, (owner, name) -> null, (owner, name) -> null);
    }

    private static EntityFields.Path resolve(Class<?> type, String... path)
    {
        return new DefinedEntityFields().resolve(type, Arrays.asList(path));
    }

    @Test
    public void aRenamedFieldIsFoundByItsDevelopmentName()
    {
        DefinedFields.install((owner, name) -> null, (owner, name) -> null, (owner, name) -> null, (owner, name) ->
                owner.equals(Mob.class.getName()) && name.equals("mount") ? "field_1_a"
                        : owner.equals(Mount.class.getName()) && name.equals("saddled") ? "field_2_b"
                        : owner.equals(Mount.class.getName()) && name.equals("age") ? "field_3_c" : null);
        ModdedMob mob = new ModdedMob();

        EntityFields.Path saddled = resolve(ModdedMob.class, "mount", "saddled");
        assertEquals(Expression.Type.BOOLEAN, saddled.type());
        assertTrue(saddled.bool(saddled.owner(mob)));
        EntityFields.Path age = resolve(ModdedMob.class, "mount", "age");
        assertEquals(7, age.number(age.owner(mob)), 0);
        assertTrue("a mod's own", resolve(ModdedMob.class, "charging").bool(mob));
        assertNull(resolve(ModdedMob.class, "mount", "wings"));
        mob.field_1_a = null;
        assertNull("nothing to read it from", saddled.owner(mob));
    }

    @Test
    public void vanillasFieldsResolve()
    {
        DefinedFields.install(VanillaEntityFields::get, VanillaEntityFields::type, VanillaModelParts::get, VanillaFieldNames::get);
        assertEquals(Expression.Type.BOOLEAN, resolve(EntityPlayer.class, "onGround").type());
        assertEquals(Expression.Type.DOUBLE, resolve(EntityPlayer.class, "ridingEntity", "posY").type());
        assertEquals(Expression.Type.BOOLEAN, resolve(EntityPlayer.class, "capabilities", "isFlying").type());
        assertEquals(Expression.Type.NUMBER, resolve(EntityLivingBase.class, "limbSwing").type());
        assertNull(resolve(Entity.class, "nothing"));
    }

    /**
     * The fields the class declares, read from its file: reflection would load the classes they're of, LWJGL's
     * too, which can't be next to the stand-in GL11 the geometry tests draw with.
     */
    private static Set<String> fieldsOf(String owner) throws IOException
    {
        Set<String> fields = new HashSet<>();
        try (InputStream stream = DefinedEntityFieldsTest.class.getResourceAsStream('/' + owner.replace('.', '/') + ".class"))
        {
            new ClassReader(stream).accept(new ClassVisitor(Opcodes.ASM5)
            {
                @Override
                public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value)
                {
                    fields.add(name);
                    return null;
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        return fields;
    }

    /** Every name of the table is one of the class it's said of, in the names this runs with, and is given back. */
    @Test
    public void theTableNamesVanillasFields() throws Exception
    {
        int checked = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(VanillaFieldNames.class.getResourceAsStream("vanilla_fields.txt"))))
        {
            String owner = null;
            Set<String> fields = new HashSet<>();
            for (String line = reader.readLine(); line != null; line = reader.readLine())
            {
                if (line.startsWith("#")) continue;
                if (!line.startsWith("\t"))
                {
                    owner = line;
                    fields = fieldsOf(owner);
                    continue;
                }
                String[] names = line.trim().split(" ");
                assertTrue(line + " of " + owner, fields.contains(names[0]));
                assertEquals(names[1], VanillaFieldNames.get(owner, names[0]));
                checked++;
            }
        }
        assertTrue(checked > 1000);
    }

}
