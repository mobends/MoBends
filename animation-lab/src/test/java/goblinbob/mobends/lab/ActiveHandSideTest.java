package goblinbob.mobends.lab;

import com.google.gson.JsonParser;
import goblinbob.mobends.core.kumo.expr.Expression;
import goblinbob.mobends.core.kumo.expr.ExpressionScope;
import goblinbob.mobends.core.kumo.state.KumoContext;
import goblinbob.mobends.core.kumo.state.VariableTable;
import goblinbob.mobends.lab.sim.EntityKind;
import goblinbob.mobends.lab.sim.LabBootstrap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@code core:active_hand_side}: the side of the hand using an item, neither while none is used. */
class ActiveHandSideTest
{

    private final LivingEntity player;

    ActiveHandSideTest()
    {
        LabBootstrap.ensure();
        ClientLevel world = new ClientLevel();
        Minecraft.getInstance().level = world;
        Minecraft.getInstance().player = new LocalPlayer(world);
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
        player.usingItem = true;
        assertUsing(false, true, "the main hand");
        player.setUsedItemHand(InteractionHand.OFF_HAND);
        assertUsing(true, false, "the off hand");
        player.setMainArm(HumanoidArm.LEFT);
        assertUsing(false, true, "a left-handed player's off hand");
        player.setUsedItemHand(InteractionHand.MAIN_HAND);
        assertUsing(true, false, "a left-handed player's main hand");
    }

    /** The game remembers the hand last used after the item is put away. */
    @Test
    void itIsNeitherSideWhileNoItemIsUsed() throws Exception
    {
        assertUsing(false, false, "before using any item");
        player.setUsedItemHand(InteractionHand.OFF_HAND);
        assertUsing(false, false, "after using the off hand");
    }

}
