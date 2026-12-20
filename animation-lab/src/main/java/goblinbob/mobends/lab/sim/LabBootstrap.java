package goblinbob.mobends.lab.sim;

import goblinbob.mobends.MoBends;
import goblinbob.mobends.core.data.EntityComponents;
import goblinbob.mobends.core.kumo.MinecraftKumoOperations;
import goblinbob.mobends.core.kumo.InstalledMods;
import goblinbob.mobends.core.kumo.MinecraftVersion;
import goblinbob.mobends.core.kumo.driver.DriverRegistry;
import goblinbob.mobends.core.kumo.expr.EntityFields;
import goblinbob.mobends.core.vanilla.VanillaEntityFields;
import goblinbob.mobends.standard.client.renderer.entity.SwordTrail;
import goblinbob.mobends.standard.data.CapeWave;
import goblinbob.mobends.standard.kumo.CapeDriver;
import goblinbob.mobends.standard.compat.pal.PalOperations;
import goblinbob.mobends.standard.kumo.MoBendsOperations;
import goblinbob.mobends.standard.kumo.SwordTrailDriver;
import goblinbob.mobends.standard.kumo.spider.SpiderIdleLegsDriver;
import goblinbob.mobends.standard.kumo.spider.SpiderIdleLegsTemplate;
import goblinbob.mobends.standard.kumo.spider.SpiderLegs;
import goblinbob.mobends.standard.kumo.spider.SpiderMovingLegsDriver;
import goblinbob.mobends.standard.kumo.spider.SpiderMovingLegsTemplate;

/**
 * Mirrors the registrations {@code MoBends.init} and {@code CoreClient.init} perform in the mod, for
 * the parts of it that the animation code needs.
 */
public class LabBootstrap
{
    private static boolean done = false;

    public static synchronized void ensure()
    {
        if (done) return;
        done = true;
        // What core:minecraft_version compares with: the version the stand-ins are.
        MinecraftVersion.set(MoBends.MINECRAFT);
        // No other mods are installed in the lab.
        InstalledMods.set(modId -> null);
        MinecraftKumoOperations.register();
        MoBendsOperations.register();
        PalOperations.register(player -> !player.activePalBones.isEmpty(),
                bone -> player -> player.activePalBones.contains(bone));
        DriverRegistry.INSTANCE.register("mobends:cape", CapeDriver::create, CapeDriver.Template.class);
        DriverRegistry.INSTANCE.register("mobends:sword_trail", SwordTrailDriver::create, SwordTrailDriver.Template.class);
        DriverRegistry.INSTANCE.register("mobends:spider_idle_legs", SpiderIdleLegsDriver::create, SpiderIdleLegsTemplate.class);
        DriverRegistry.INSTANCE.register("mobends:spider_moving_legs", SpiderMovingLegsDriver::create, SpiderMovingLegsTemplate.class);
        EntityFields.install(new VanillaEntityFields());
        EntityComponents.register("mobends:spider_legs", SpiderLegs::new);
        EntityComponents.register("mobends:sword_trail", data -> new SwordTrail());
        EntityComponents.register("mobends:cape_wave", data -> new CapeWave(data.getEntity()));
    }
}
