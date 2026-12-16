package goblinbob.mobends.lab;

import goblinbob.mobends.lab.PlayerRuns.Run;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

import static goblinbob.mobends.lab.PlayerRuns.run;
import static org.junit.jupiter.api.Assertions.*;

class LongSwingTest
{

    @Test
    void oneClickWithALongSwingSlashesOnce() throws Exception
    {
        Run run = run(60, (tick, in) -> {
            in.mainHand = new ItemStack(Items.IRON_SWORD);
            in.swingDuration = 10;
            if (tick == 10) in.attack = true;
        });
        assertTrue(run.actionNodes.contains("slash_up"), "the slash didn't play: " + run.actionNodes);
        assertFalse(run.actionNodes.contains("slash_down"), "one click slashed twice: " + run.actionNodes);
    }
}
