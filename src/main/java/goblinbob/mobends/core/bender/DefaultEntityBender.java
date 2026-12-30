package goblinbob.mobends.core.bender;

import goblinbob.mobends.core.client.MutatedRenderer;
import goblinbob.mobends.core.data.IEntityDataFactory;
import goblinbob.mobends.core.mutators.IMutatorFactory;
import net.minecraft.entity.EntityLivingBase;

import javax.annotation.Nullable;

public class DefaultEntityBender<T extends EntityLivingBase> extends EntityBender<T>
{

    private final IEntityDataFactory<T> entityDataFactory;
    private final IMutatorFactory<T> mutatorFactory;

    public DefaultEntityBender(String key, @Nullable String unlocalizedName,
                               IEntityDataFactory<T> entityDataFactory, IMutatorFactory<T> mutatorFactory,
                               MutatedRenderer<T> renderer)
    {
        super(key, unlocalizedName, renderer);

        this.entityDataFactory = entityDataFactory;
        this.mutatorFactory = mutatorFactory;
    }

    @Override
    public IEntityDataFactory<T> getDataFactory()
    {
        return entityDataFactory;
    }

    @Override
    public IMutatorFactory<T> getMutatorFactory()
    {
        return mutatorFactory;
    }

}
