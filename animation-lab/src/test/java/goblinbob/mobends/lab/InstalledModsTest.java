package goblinbob.mobends.lab;

import com.google.gson.JsonParser;
import goblinbob.mobends.core.kumo.InstalledMods;
import goblinbob.mobends.core.kumo.expr.Expression;
import goblinbob.mobends.core.kumo.expr.ExpressionScope;
import goblinbob.mobends.core.kumo.state.KumoContext;
import goblinbob.mobends.core.kumo.state.VariableTable;
import goblinbob.mobends.core.kumo.state.template.MalformedKumoTemplateException;
import goblinbob.mobends.core.types.ExtensionDefinition;
import goblinbob.mobends.lab.sim.EntityKind;
import goblinbob.mobends.lab.sim.LabBootstrap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.world.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** What a pack for every version can ask about the other mods, Player Animation Library included. */
class InstalledModsTest
{

    @BeforeEach
    void install()
    {
        LabBootstrap.ensure();
        InstalledMods.set(modId -> "mobends".equals(modId) ? "2.0.0-alpha.3" : null);
    }

    @AfterEach
    void restoreLab()
    {
        InstalledMods.set(modId -> null);
    }

    private static boolean applies(String when) throws Exception
    {
        return ExtensionDefinition.parse(("{'formatVersion': 2, 'id': 'pack:walk', 'type': 'mobends:player',"
                + " 'animator': 'pack:bends/animators/walk.json', '@when': " + when + "}").replace('\'', '"')).applies();
    }

    @Test
    void anExtensionCanBeForAnInstalledMod() throws Exception
    {
        assertTrue(applies("{'core:mod_loaded': ['mobends']}"));
        assertFalse(applies("{'core:mod_loaded': ['bettercombat']}"));
        assertTrue(applies("{'core:mod_version': ['mobends', '>=', '2.0']}"));
        assertFalse(applies("{'core:mod_version': ['bettercombat', '>=', '1.0']}"));
    }

    private static boolean holdsForAPlayer(String condition) throws Exception
    {
        World world = new World();
        Minecraft.getMinecraft().theWorld = world;
        Minecraft.getMinecraft().thePlayer = new EntityPlayerSP(world);
        EntityLivingBase player = EntityKind.PLAYER.createEntity(world);
        KumoContext context = new KumoContext();
        context.beginFrame(EntityKind.PLAYER.createData(player, 0), 1F);
        return Expression.compile(JsonParser.parseString(condition.replace('\'', '"')),
                ExpressionScope.root(new VariableTable()).forEntity(player.getClass()), Expression.Type.BOOLEAN).test(context);
    }

    @Test
    void playerAnimationLibraryIsKnownButNeverPlays() throws Exception
    {
        assertFalse(holdsForAPlayer("{'mobends:compat_pal_animation_playing': []}"));
        for (String bone : new String[] {"head", "torso", "right_arm", "left_arm", "right_leg", "left_leg"})
        {
            assertFalse(holdsForAPlayer("{'mobends:compat_pal_bone_active': ['" + bone + "']}"));
        }
        assertThrows(MalformedKumoTemplateException.class,
                () -> holdsForAPlayer("{'mobends:compat_pal_bone_active': ['tail']}"));
    }

}
