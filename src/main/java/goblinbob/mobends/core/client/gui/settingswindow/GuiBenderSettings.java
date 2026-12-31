package goblinbob.mobends.core.client.gui.settingswindow;

import goblinbob.mobends.core.client.gui.elements.GuiCustomButton;
import goblinbob.mobends.core.client.gui.elements.GuiSmallToggleButton;
import goblinbob.mobends.core.client.gui.elements.IGuiListElement;
import goblinbob.mobends.core.client.preview.EntityPreview;
import goblinbob.mobends.core.types.EntityType;
import goblinbob.mobends.core.types.EntityTypeRegistry;
import goblinbob.mobends.core.util.Draw;
import goblinbob.mobends.core.util.UIScissorHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

/**
 * A row of the Settings window, for one type: its mob animated in its frame, its name and where it
 * comes from, its switch, the buttons that order the types of the mob and the type's extensions,
 * and the one that opens its options. The mob walks while the row is hovered, and the row is
 * dimmed while the type is off.
 */
public class GuiBenderSettings implements IGuiListElement
{

    private static final int HEIGHT = 40;
    private static final int FRAME_SIZE = 36;
    /** Inside the frame's 2px border, what the mob is clipped to. */
    private static final int THUMBNAIL_SIZE = FRAME_SIZE - 4;
    /** The hitbox fits this, leaving a little room around it. */
    private static final int MOB_SIZE = THUMBNAIL_SIZE - 4;
    private static final int TEXT_X = FRAME_SIZE + 6;
    private static final int BUTTON_HEIGHT = 14;

    private final GuiBenderList list;
    private final EntityType type;
    private final EntityPreview preview;
    private final String source;
    private final Minecraft mc;
    private final GuiSmallToggleButton toggleButton;
    /** Opens the order of the mob's types; only there when more than one can animate it. */
    private final GuiCustomButton orderButton;
    private final Runnable onOpenOrder;
    /** Opens the order of the type's extensions; only there when it has more than one. */
    private final GuiCustomButton extensionsButton;
    private final Runnable onOpenExtensions;
    /** Opens its options; only there when it has any. */
    private final GuiCustomButton optionsButton;
    private final Runnable onOpenOptions;

    private int x, y;
    private int width;
    private int mouseX, mouseY;
    private boolean hovered;
    private int listOrder;

    public GuiBenderSettings(GuiBenderList list, EntityType type, EntityPreview preview,
                             int typeCount, Runnable onOpenOrder, int extensionCount, Runnable onOpenExtensions,
                             int optionCount, Runnable onOpenOptions)
    {
        this.list = list;
        this.type = type;
        this.preview = preview;
        this.source = sourceOf(type);
        this.mc = Minecraft.getMinecraft();
        this.toggleButton = new GuiSmallToggleButton();
        this.toggleButton.setToggleState(type.isEnabled());
        this.orderButton = typeCount > 1 ? compactButton(I18n.format("mobends.gui.typeorder.button", typeCount)) : null;
        this.onOpenOrder = onOpenOrder;
        this.extensionsButton = extensionCount > 1 ? compactButton(I18n.format("mobends.gui.extensionorder.button", extensionCount)) : null;
        this.onOpenExtensions = onOpenExtensions;
        this.optionsButton = optionCount > 0 ? compactButton(I18n.format("mobends.gui.options.button", optionCount)) : null;
        this.onOpenOptions = onOpenOptions;
    }

    private GuiCustomButton compactButton(String text)
    {
        // An even width, so the button's halves meet.
        final int textWidth = Minecraft.getMinecraft().fontRendererObj.getStringWidth(text);
        return new GuiCustomButton((textWidth + 11) & ~1, BUTTON_HEIGHT, text);
    }

    public void initGui(int x, int y)
    {
        this.x = x;
        this.y = y;
        this.width = list.getRowWidth();
        this.toggleButton.initGui(x + width - 34, y + 10);
        int buttonX = x + TEXT_X;
        if (orderButton != null)
        {
            this.orderButton.setPosition(buttonX, y + 23);
            buttonX += orderButton.width + 3;
        }
        if (extensionsButton != null)
        {
            this.extensionsButton.setPosition(buttonX, y + 23);
            buttonX += extensionsButton.width + 3;
        }
        if (optionsButton != null)
            this.optionsButton.setPosition(buttonX, y + 23);
    }

    @Override
    public boolean handleMouseClicked(int mouseX, int mouseY, int mouseButton)
    {
        if (toggleButton.mouseClicked(mouseX, mouseY, mouseButton))
        {
            EntityTypeRegistry.INSTANCE.setEnabled(type, toggleButton.getToggleState());
            return true;
        }

        if (orderButton != null && mouseButton == 0 && orderButton.mousePressed(mouseX, mouseY))
        {
            onOpenOrder.run();
            return true;
        }

        if (extensionsButton != null && mouseButton == 0 && extensionsButton.mousePressed(mouseX, mouseY))
        {
            onOpenExtensions.run();
            return true;
        }

        if (optionsButton != null && mouseButton == 0 && optionsButton.mousePressed(mouseX, mouseY))
        {
            onOpenOptions.run();
            return true;
        }

        return false;
    }

    public void update(int mouseX, int mouseY)
    {
        toggleButton.update(mouseX, mouseY);
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + HEIGHT;
        preview.tick(hovered);
    }

    public void draw(float partialTicks)
    {
        final boolean animated = type.isEnabled();

        GlStateManager.color(1F, 1F, 1F, 1F);
        GlStateManager.enableBlend();
        mc.getTextureManager().bindTexture(GuiBenderList.LIST_TEXTURE);
        Draw.borderBox(x + 4, y + 4, width - 8, HEIGHT - 8, 4, hovered ? 140 : 130, 0);
        Draw.borderBox(x + 4, y + 4, FRAME_SIZE - 4, FRAME_SIZE - 4, 2, 150, 0);

        drawThumbnail(animated, partialTicks);

        final int textWidth = width - 34 - 4 - TEXT_X;
        final boolean hasButtons = orderButton != null || extensionsButton != null || optionsButton != null;
        final int nameY = y + (hasButtons ? 4 : 10);
        mc.fontRendererObj.drawStringWithShadow(mc.fontRendererObj.trimStringToWidth(type.getLocalizedName(), textWidth),
                x + TEXT_X, nameY, animated ? 0xffffff : 0x8a8a8a);
        mc.fontRendererObj.drawString(mc.fontRendererObj.trimStringToWidth(source, textWidth),
                x + TEXT_X, nameY + 11, animated ? 0x9a9a9a : 0x626262);

        toggleButton.draw();
        if (orderButton != null)
            orderButton.drawButton(mouseX, mouseY, partialTicks);
        if (extensionsButton != null)
            extensionsButton.drawButton(mouseX, mouseY, partialTicks);
        if (optionsButton != null)
            optionsButton.drawButton(mouseX, mouseY, partialTicks);
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    private void drawThumbnail(boolean animated, float partialTicks)
    {
        final int left = x + 2 + 2;
        final int top = y + 2 + 2;
        GlStateManager.disableTexture2D();
        Draw.rectangleVerticalGradient(left, top, THUMBNAIL_SIZE, THUMBNAIL_SIZE, 0xff2c2c2c, 0xff171717);

        // The list's content is drawn scrolled; the clip is on the screen.
        UIScissorHelper.INSTANCE.push(list.getAbsoluteX() + left, list.getAbsoluteY() - list.getScrollAmount(partialTicks) + top,
                THUMBNAIL_SIZE, THUMBNAIL_SIZE);
        GlStateManager.pushMatrix();
        GlStateManager.translate(left + THUMBNAIL_SIZE / 2F, top + THUMBNAIL_SIZE / 2F, 0F);
        preview.draw(MOB_SIZE, partialTicks);
        GlStateManager.popMatrix();

        if (!animated)
        {
            GlStateManager.disableDepth();
            Draw.rectangle(left, top, THUMBNAIL_SIZE, THUMBNAIL_SIZE, 0x80000000);
            GlStateManager.enableDepth();
        }
        UIScissorHelper.INSTANCE.pop();
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    /**
     * The type's id, which tells apart the types of one mob, and where it comes from: its resource
     * pack ("somepack:zombie · from Some Pack"), or else the mod that adds the mob.
     */
    private static String sourceOf(EntityType type)
    {
        if (type.getResourcePack() != null)
        {
            return I18n.format("mobends.gui.settings.from_pack", type.getId(), type.getResourcePack());
        }
        final ResourceLocation mob = type.getMob();
        return mob == null ? type.getSource() : type.getId() + " · " + modName(mob.getResourceDomain());
    }

    private static String modName(String modId)
    {
        final ModContainer mod = Loader.instance().getIndexedModList().get(modId);
        if (mod != null)
            return mod.getName();
        return "minecraft".equals(modId) ? "Minecraft" : modId;
    }

    @Override
    public int getX()
    {
        return x;
    }

    @Override
    public int getY()
    {
        return y;
    }

    @Override
    public int getHeight()
    {
        return HEIGHT;
    }

    @Override
    public int getOrder()
    {
        return listOrder;
    }

    @Override
    public void setOrder(int order)
    {
        listOrder = order;
    }

}
