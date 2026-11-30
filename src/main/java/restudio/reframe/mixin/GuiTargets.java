package restudio.reframe.mixin;

final class GuiTargets {
    //#if MC >= 26.1
    static final String GRAPHICS = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;";
    static final String RENDER = "extractRenderState";
    static final String BACKGROUND = "extractBackground";
    //#else
    static final String GRAPHICS = "Lnet/minecraft/client/gui/GuiGraphics;";
    static final String RENDER = "render";
    static final String BACKGROUND = "renderBackground";
    //#endif

    //#if MC >= 26.3
    static final String PIPELINE = "Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;";
    //#elseif MC >= 1.21.6
    static final String PIPELINE = "Lcom/mojang/blaze3d/pipeline/RenderPipeline;";
    //#endif

    private GuiTargets() {
    }
}
