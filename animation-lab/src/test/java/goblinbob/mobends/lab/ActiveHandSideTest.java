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
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@code core:active_hand_side}: the side of the hand using an item, neither while none is used. */
class ActiveHandSideTest
{

    private final EntityPlayer player;

    ActiveHandSideTest()
    {
        LabBootstrap.ensure();
        World world = new World();
        Minecraft.getMinecraft().theWorld = world;
        Minecraft.getMinecraft().thePlayer = new EntityPlayerSP(world);
        player = (EntityPlayer) EntityKind.PLAYER.createEntity(world);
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

    /** 1.8.9 has one hand, the right. */
    @Test
    void itIsTheRightWhileAnItemIsUsed() throws Exception
    {
        assertUsing(false, false, "before using an item");
        player.itemInUse = new ItemStack(Items.bow);
        assertUsing(false, true, "using an item");
        player.itemInUse = null;
        assertUsing(false, false, "after using an item");
    }

}
