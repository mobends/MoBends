package goblinbob.mobends.core.configuration;

import net.minecraftforge.fml.relauncher.FMLInjectionData;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;

import static org.junit.Assert.*;

/** What the Mo' Bends menu saves is there after a restart, and what it resets is gone. */
public class CoreClientConfigTest
{
    private static final String OPTION = "mobends:player#spin_attack";

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private File file;

    @Before
    public void setUp() throws Exception
    {
        file = new File(folder.getRoot(), "mobends.cfg");
        // Forge's Configuration asks where the game is, which only a running one knows.
        Field home = FMLInjectionData.class.getDeclaredField("minecraftHome");
        home.setAccessible(true);
        home.set(null, folder.getRoot());
    }

    @Test
    public void optionsAreKept() throws Exception
    {
        CoreClientConfig config = start();
        config.setOptionValue(OPTION, 0.0);
        assertEquals(Collections.singletonMap(OPTION, 0.0), config.getOptionValues());
        config.save();

        config = start();
        assertEquals(Collections.singletonMap(OPTION, 0.0), config.getOptionValues());
        config.setOptionValue(OPTION, null);
        config.save();

        assertEquals("back to its default", Collections.emptyMap(), start().getOptionValues());
    }

    @Test
    public void ranksAreKept() throws Exception
    {
        CoreClientConfig config = start();
        config.setTypeRank("mobends:zombie", 2);
        config.setExtensionRank("pack:hat", 3);
        config.save();

        config = start();
        assertEquals(2, config.getTypeRank("mobends:zombie"));
        assertEquals(3, config.getExtensionRank("pack:hat"));
        config.clearTypeRank("mobends:zombie");
        config.clearExtensionRank("pack:hat");
        config.save();

        config = start();
        assertEquals(0, config.getTypeRank("mobends:zombie"));
        assertEquals(0, config.getExtensionRank("pack:hat"));
    }

    @Test
    public void aMigratedSettingLeavesTheOptionTheUserSet() throws Exception
    {
        Files.write(file.toPath(), String.join("\n", "general {", "    B:performSpinAttack=false", "}",
                "options {", "    D:\"" + OPTION + "\"=1.0", "}", "").getBytes(StandardCharsets.UTF_8));

        start().migrateToOption("performSpinAttack", OPTION);

        assertEquals(Collections.singletonMap(OPTION, 1.0), start().getOptionValues());
    }

    /** The configuration read from the file, as when the game starts. */
    private CoreClientConfig start() throws Exception
    {
        Field shared = CoreConfig.class.getDeclaredField("shared");
        shared.setAccessible(true);
        shared.set(null, null);
        return new CoreClientConfig(file);
    }
}
