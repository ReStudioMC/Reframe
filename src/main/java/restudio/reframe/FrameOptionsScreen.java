package restudio.reframe;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import restudio.reframe.FrameSettings.Options;
import restudio.reframe.FrameSettings.TitleMode;

final class FrameOptionsScreen extends Screen {
    private static final Component SAVING = Component.translatable("reframe.options.saving");
    private static final int OPTION_WIDTH = 220;
    private final Screen parent;
    private HeaderAndFooterLayout layout;
    private CycleButton<Boolean> background;
    private CycleButton<TitleMode> titleMode;
    private EditBox customTitle;
    private Button done;
    private boolean saving;

    FrameOptionsScreen(Screen parent) {
        super(Component.translatable("reframe.options.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        Options options = FrameSettings.options();
        layout = new HeaderAndFooterLayout(this);
        layout.addTitleHeader(title, font);
        LinearLayout contents = layout.addToContents(LinearLayout.vertical().spacing(6));
        Component solid = Component.translatable("reframe.options.background.solid");
        Component scene = Component.translatable("reframe.options.background.scene");
        //#if MC >= 1.21.11
        CycleButton.Builder<Boolean> backgroundBuilder = CycleButton.booleanBuilder(solid, scene, options.solidTitle());
        CycleButton.Builder<TitleMode> titleBuilder = CycleButton.builder(mode -> Component.translatable("reframe.options.title_mode." + mode.id()), options.titleMode());
        //#else
        CycleButton.Builder<Boolean> backgroundBuilder = CycleButton.booleanBuilder(solid, scene).withInitialValue(options.solidTitle());
        CycleButton.Builder<TitleMode> titleBuilder = CycleButton.<TitleMode>builder(mode -> Component.translatable("reframe.options.title_mode." + mode.id()))
                .withInitialValue(options.titleMode());
        //#endif
        background = contents.addChild(backgroundBuilder.create(0, 0, OPTION_WIDTH, Button.DEFAULT_HEIGHT, Component.translatable("reframe.options.background")));
        titleMode = contents.addChild(titleBuilder.withValues(TitleMode.values())
                .create(0, 0, OPTION_WIDTH, Button.DEFAULT_HEIGHT, Component.translatable("reframe.options.title_mode"), (button, mode) -> updateControls()));
        customTitle = contents.addChild(new EditBox(font, OPTION_WIDTH, Button.DEFAULT_HEIGHT, Component.translatable("reframe.options.custom_title")));
        customTitle.setMaxLength(FrameSettings.MAX_TITLE_LENGTH);
        customTitle.setHint(Component.translatable("reframe.options.custom_title_hint"));
        customTitle.setValue(options.customTitle());
        done = layout.addToFooter(Button.builder(CommonComponents.GUI_DONE, button -> save()).width(200).build());
        updateControls();
        layout.visitWidgets(this::addRenderableWidget);
        repositionElements();
    }

    @Override
    protected void repositionElements() {
        layout.arrangeElements();
    }

    @Override
    public void tick() {
        updateControls();
    }

    @Override
    public void onClose() {
        if (!saving) {
            setScreen(parent);
        }
    }

    private void save() {
        if (FrameSettings.saving()) {
            return;
        }
        saving = true;
        updateControls();
        Options next = new Options(background.getValue(), titleMode.getValue(), customTitle.getValue());
        FrameSettings.save(next).whenCompleteAsync((saved, failure) -> {
            saving = false;
            updateControls();
            if (!isOpen()) {
                return;
            }
            if (failure == null && saved) {
                onClose();
                return;
            }
            setScreen(new AlertScreen(
                    () -> setScreen(this),
                    title,
                    Component.translatable("reframe.options.save_failed")
            ));
        }, minecraft);
    }

    private void setScreen(Screen screen) {
        //#if MC >= 26.2
        minecraft.gui.setScreen(screen);
        //#else
        minecraft.setScreen(screen);
        //#endif
    }

    private boolean isOpen() {
        //#if MC >= 26.2
        return minecraft.gui.screen() == this;
        //#else
        return minecraft.screen == this;
        //#endif
    }

    private void updateControls() {
        background.active = !saving;
        titleMode.active = !saving;
        boolean custom = titleMode.getValue() == TitleMode.CUSTOM;
        customTitle.setVisible(custom);
        customTitle.active = custom && !saving;
        customTitle.setEditable(customTitle.active);
        done.active = !saving && !FrameSettings.saving();
        done.setMessage(done.active ? CommonComponents.GUI_DONE : SAVING);
    }
}
