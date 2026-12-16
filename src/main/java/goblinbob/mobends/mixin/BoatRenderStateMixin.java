package goblinbob.mobends.mixin;

//? if >=26.1 {
/*import goblinbob.mobends.standard.kumo.Rowing;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import javax.annotation.Nullable;

@Mixin(BoatRenderState.class)
public abstract class BoatRenderStateMixin implements Rowing.Holder {
    @Unique
    @Nullable
    private Rowing.Oars mobends$oars;

    @Override
    @Nullable
    public Rowing.Oars mobends$oars() {
        return mobends$oars;
    }

    @Override
    public void mobends$setOars(@Nullable Rowing.Oars oars) {
        mobends$oars = oars;
    }
}
*///?}
