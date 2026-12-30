package goblinbob.mobends.lab;

import com.google.gson.JsonParser;
import goblinbob.mobends.core.kumo.expr.Expression;
import goblinbob.mobends.core.kumo.expr.ExpressionScope;
import goblinbob.mobends.core.kumo.state.KumoContext;
import goblinbob.mobends.core.kumo.state.VariableTable;
import goblinbob.mobends.lab.sim.EntityKind;
import goblinbob.mobends.lab.sim.LabBootstrap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.world.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@code core:active_hand_side}: the side of the hand using an item, neither while none is used. */
class ActiveHandSideTest
{

    private final EntityLivingBase player;

    ActiveHandSideTest()
    {
        LabBootstrap.ensure();
        World world = new World();
        Minecraft.getMinecraft().world = world;
        Minecraft.getMinecraft().player = new EntityPlayerSP(world);
        player = EntityKind.PLAYER.createEntity(world);
    }

    private void assertUsing(boolean left, boolean right, String when) throws Exception
    {
        assertEquals(left, holds("left"), "left, " + when);
        assertEquals(right, holds("right"), "right, " + when);
    }

    private boolean holds(String side) throws Exception
    {
        KumoContext context = new KumoContext();
        context.beginFrame(EntityKind.PLAYER.createData(player, 0), 1F);
        return Expression.compile(JsonParser.parseString("{\"core:active_hand_side\": [\"" + side + "\"]}"),
                ExpressionScope.root(new VariableTable()).forEntity(player.getClass()), Expression.Type.BOOLEAN).test(context);
    }

    @Test
    void itIsTheSideOfTheHandUsingAnItem() throws Exception
    {
        player.itemInUseCount = 20;
        assertUsing(false, true, "the main hand");
        player.activeHand = EnumHand.OFF_HAND;
        assertUsing(true, false, "the off hand");
        player.primaryHand = EnumHandSide.LEFT;
        assertUsing(false, true, "a left-handed player's off hand");
        player.activeHand = EnumHand.MAIN_HAND;
        assertUsing(true, false, "a left-handed player's main hand");
    }

    /** The game remembers the hand last used after the item is put away. */
    @Test
    void itIsNeitherSideWhileNoItemIsUsed() throws Exception
    {
        assertUsing(false, false, "before using any item");
        player.activeHand = EnumHand.OFF_HAND;
        assertUsing(false, false, "after using the off hand");
    }

}
