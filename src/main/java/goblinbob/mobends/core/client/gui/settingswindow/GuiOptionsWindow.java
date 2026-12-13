package goblinbob.mobends.core.client.gui.settingswindow;

import goblinbob.mobends.core.kumo.option.KumoOption;
import goblinbob.mobends.core.kumo.option.OptionSet;
import goblinbob.mobends.core.types.EntityType;
import goblinbob.mobends.core.types.EntityTypeRegistry;
import goblinbob.mobends.core.types.Extension;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * The options of a type, its model and its own extensions. Changes apply at once.
 * Reset restores each option to its default.
 */
public class GuiOptionsWindow extends GuiEntryWindow<GuiOptionEntry> {
    /** An option, with where it comes from. */
    public static final class Entry {
        public final KumoOption option;
        public final String source;

        Entry(KumoOption option, String source) {
            this.option = option;
            this.source = source;
        }
    }

    /** Model options are shared by all types using that model. */
    public static List<Entry> optionsOf(EntityType type) {
        List<Entry> entries = new ArrayList<>();
        if (type.getModel() != null) {
            add(entries, type.getModel().definition().options(), Component.translatable("mobends.gui.options.model").getString());
        }
        add(entries, type.getOptions(), Component.translatable("mobends.gui.options.type", type.getId()).getString());
        for (Extension extension : EntityTypeRegistry.INSTANCE.getExtensionsFor(type)) {
            add(entries, extension.getOptions(), Component.translatable("mobends.gui.options.extension", extension.getId()).getString());
        }
        return entries;
    }

    private static void add(List<Entry> entries, OptionSet options, String source) {
        for (KumoOption option : options.all()) {
            entries.add(new Entry(option, source));
        }
    }

    private final List<Entry> entries;

    public GuiOptionsWindow(EntityType type, @Nullable Screen exit) {
        super(Component.translatable("mobends.gui.options.title", type.getId()), exit);
        this.entries = optionsOf(type);
        for (Entry entry : entries) {
            entryList.addElement(new GuiOptionEntry(entry.option, entry.source));
        }
    }

    @Override
    protected Component getHint() {
        return Component.translatable("mobends.gui.options.hint");
    }

    @Override
    protected void reset() {
        for (Entry entry : entries) {
            entry.option.reset();
        }
    }
}
