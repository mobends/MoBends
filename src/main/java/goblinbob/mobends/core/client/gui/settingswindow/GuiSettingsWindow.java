package goblinbob.mobends.core.client.gui.settingswindow;

import goblinbob.mobends.core.Core;
import goblinbob.mobends.core.client.event.DataUpdateHandler;
import goblinbob.mobends.core.client.gui.GuiBendsMenu;
import goblinbob.mobends.core.client.gui.elements.GuiCompactTextField;
import goblinbob.mobends.core.client.preview.EntityPreview;
import goblinbob.mobends.core.client.preview.PreviewWorld;
import goblinbob.mobends.core.types.EntityType;
import goblinbob.mobends.core.types.EntityTypeRegistry;
import goblinbob.mobends.core.util.Draw;
import goblinbob.mobends.core.ModStatics;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import goblinbob.mobends.core.configuration.CoreConfig;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.client.config.GuiConfig;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class GuiSettingsWindow extends GuiScreen
{

    public static final ResourceLocation BACKGROUND_TEXTURE = new ResourceLocation(ModStatics.MODID,
            "textures/gui/settings_window.png");
    public static final int EDITOR_WIDTH = 280;
    /** The least height; the window grows with the screen up to the max, clear of its edges and the back button. */
    public static final int EDITOR_HEIGHT = 177;
    private static final int MAX_EDITOR_HEIGHT = 400;
    private static final int SCREEN_MARGIN = 40;
    private static final int COMPONENT_BUTTON_BACK = 0;
    private static final int COMPONENT_QUERY_INPUT = 1;
    private static final int COMPONENT_BUTTON_MORE_SETTINGS = 2;

    private int x, y;
    private int editorHeight = EDITOR_HEIGHT;

    private GuiCompactTextField filterQueryInput;
    private final GuiBenderList bendsSettingsListUI = new GuiBenderList(0, 0, EDITOR_WIDTH - 10, EDITOR_HEIGHT - 10 - 20);

    /** Where the mobs of the rows stand, closed with the window; null if it can't be made. */
    @Nullable
    private final PreviewWorld previewWorld = makePreviewWorld();
    /** Each type's mob, kept while searching. */
    private final Map<EntityType, EntityPreview> previews = new HashMap<>();

    private String query;
    /** Where leaving the Mo' Bends menus goes: the game (null), or the Mods list it was opened from. */
    @Nullable
    private final GuiScreen exit;

    public GuiSettingsWindow(@Nullable GuiScreen exit)
    {
        super();
        this.exit = exit;

        fetchBenders();
    }

    @Override
    public void initGui()
    {
        super.initGui();

        Keyboard.enableRepeatEvents(true);

        this.editorHeight = Math.max(EDITOR_HEIGHT, Math.min(MAX_EDITOR_HEIGHT, this.height - 2 * SCREEN_MARGIN));
        this.x = (this.width - EDITOR_WIDTH) / 2;
        this.y = (this.height - editorHeight) / 2;

        buttonList.clear();
        buttonList.add(new GuiButton(COMPONENT_BUTTON_BACK, 10, height - 30, 60, 20, I18n.format("mobends.gui.back")));
        // Forge's screen for the mod's configuration file.
        final String moreSettings = I18n.format("mobends.gui.more_settings");
        final int moreSettingsWidth = this.fontRendererObj.getStringWidth(moreSettings) + 20;
        buttonList.add(new GuiButton(COMPONENT_BUTTON_MORE_SETTINGS, width - 10 - moreSettingsWidth, height - 30, moreSettingsWidth, 20, moreSettings));
        filterQueryInput = new GuiCompactTextField(COMPONENT_QUERY_INPUT, this.fontRendererObj, x + 6, y + 6, 150, 16);
        filterQueryInput.setFocused(true);
        filterQueryInput.setPlaceholderText(I18n.format("mobends.gui.search"));
        bendsSettingsListUI.setHeight(editorHeight - 10 - 20);
        bendsSettingsListUI.initGui(this.x + 9, this.y + 9 + 20);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks)
    {
        this.drawDefaultBackground();

        mc.getTextureManager().bindTexture(BACKGROUND_TEXTURE);
        // Container
        Draw.borderBox(x + 4, y + 4, EDITOR_WIDTH, editorHeight, 4, 36, 126);
        // Title background
        Draw.texturedModalRect(x, y - 13, 101, 0, 4, 16);
        Draw.texturedModalRect(x + 4, y - 13, EDITOR_WIDTH - 16, 16, 105, 0, 1, 16);
        Draw.texturedModalRect(x + EDITOR_WIDTH - 17, y - 13, 106, 0, 19, 16);

        bendsSettingsListUI.draw(DataUpdateHandler.partialTicks);

        fontRendererObj.drawStringWithShadow(I18n.format("mobends.gui.settings"), this.x + 6, this.y - 9, 0xffffff);
        filterQueryInput.drawTextBox();

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public void updateScreen()
    {
        super.updateScreen();

        final int mouseX = Mouse.getEventX() * this.width / this.mc.displayWidth;
        final int mouseY = this.height - Mouse.getEventY() * this.height / this.mc.displayHeight - 1;

        bendsSettingsListUI.update(mouseX, mouseY);
        filterQueryInput.updateCursorCounter();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException
    {
        super.mouseClicked(mouseX, mouseY, mouseButton);

        bendsSettingsListUI.handleMouseClicked(mouseX, mouseY, mouseButton);
        filterQueryInput.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int mouseButton)
    {
        super.mouseReleased(mouseX, mouseY, mouseButton);

        bendsSettingsListUI.handleMouseReleased(mouseX, mouseY, mouseButton);
    }

    @Override
    public void handleMouseInput() throws IOException
    {
        super.handleMouseInput();

        bendsSettingsListUI.handleMouseInput();
    }

    @Override
    public void keyTyped(char typedChar, int keyCode)
    {
        filterQueryInput.textboxKeyTyped(typedChar, keyCode);
        if (!filterQueryInput.getText().equals(query))
        {
            query = filterQueryInput.getText();
            fetchBenders();
        }

        switch (keyCode)
        {
            case 1:
                Core.saveConfiguration();
                this.mc.displayGuiScreen(exit);
                break;
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException
    {
        super.actionPerformed(button);

        switch (button.id)
        {
            case COMPONENT_BUTTON_BACK:
                goBack();
                break;
            case COMPONENT_BUTTON_MORE_SETTINGS:
                Core.saveConfiguration();
                // A new window to come back to: leaving this one closes the world of its previews.
                // Forge's screen for the options of the general category (ModConfig).
                this.mc.displayGuiScreen(new GuiConfig(new GuiSettingsWindow(exit),
                        new ConfigElement(CoreConfig.sharedConfiguration().getCategory(Configuration.CATEGORY_GENERAL)).getChildElements(),
                        ModStatics.MODID, false, false, ModStatics.NAME));
                break;
            default:
                break;
        }
    }

    private void goBack()
    {
        Core.saveConfiguration();
        this.mc.displayGuiScreen(new GuiBendsMenu(exit));
    }

    @Override
    public void onGuiClosed()
    {
        super.onGuiClosed();

        if (previewWorld != null)
            previewWorld.close();
    }

    @Nullable
    private static PreviewWorld makePreviewWorld()
    {
        try
        {
            return new PreviewWorld();
        }
        catch (Throwable e)
        {
            Core.LOG.warning("Unable to make the world of the mob previews: " + e);
            return null;
        }
    }

    public boolean doesGuiPauseGame()
    {
        return false;
    }

    /** The types whose mob's name or id holds the query, by id, but those for mobs this version doesn't have. */
    private List<EntityType> search()
    {
        final List<EntityType> found = EntityTypeRegistry.INSTANCE.getTypes();
        found.removeIf(EntityType::isForMissingMobs);
        if (query != null)
        {
            final String lowerCase = query.toLowerCase(Locale.ROOT);
            found.removeIf(type -> !type.getId().toLowerCase(Locale.ROOT).contains(lowerCase)
                    && !type.getLocalizedName().toLowerCase(Locale.ROOT).contains(lowerCase));
        }
        found.sort(Comparator.comparing(EntityType::getId));
        return found;
    }

    public void fetchBenders()
    {
        bendsSettingsListUI.clearElements();
        for (final EntityType type : search())
        {
            final int typeCount = EntityTypeRegistry.INSTANCE.getTypesFor(type).size();
            final int extensionCount = EntityTypeRegistry.INSTANCE.getExtensionsFor(type).size();
            final int optionCount = GuiOptionsWindow.optionsOf(type).size();
            final EntityPreview preview = previews.computeIfAbsent(type, row -> new EntityPreview(previewWorld, row));
            bendsSettingsListUI.addElement(new GuiBenderSettings(bendsSettingsListUI, type, preview, typeCount, () -> {
                Core.saveConfiguration();
                this.mc.displayGuiScreen(GuiOrderWindow.forTypes(type, exit));
            }, extensionCount, () -> {
                Core.saveConfiguration();
                this.mc.displayGuiScreen(GuiOrderWindow.forExtensions(type, exit));
            }, optionCount, () -> {
                Core.saveConfiguration();
                this.mc.displayGuiScreen(new GuiOptionsWindow(type, exit));
            }));
        }
    }

}
