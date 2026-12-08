package slimeknights.mantle.client.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.EntityRenderPipelineVariant;
import net.minecraft.client.renderer.pipeline.variant.ItemRenderPipelineVariant;

/**
 * Render pipelines backing Mantle's render types.
 * <p>
 * 26.3 removed core shader programs ({@code ShaderInstance}, {@code RegisterShadersEvent}); render pipelines replace them.
 * Mantle no longer needs any custom shader: in world fluids use the vanilla entity translucent cull pipeline, which applies
 * fog itself (so the old fluid fog fix shader is obsolete), and the book structure renderer uses the vanilla translucent
 * item pipeline with full bright light. Nothing needs to be registered.
 */
public final class MantleShaders {
  private MantleShaders() {}

  /** Gets the pipeline used for the book structure renderer, behind {@link MantleRenderTypes#TRANSLUCENT_FULLBRIGHT} */
  public static RenderPipeline getBlockFullBrightShader() {
    return RenderPipelines.item(new RenderPipelines.ItemParameters(ItemRenderPipelineVariant.TRANSLUCENT, null));
  }

  /** Gets the pipeline used for fluids, behind {@link MantleRenderTypes#FLUID} */
  public static RenderPipeline getFluidShader() {
    return RenderPipelines.entity(new RenderPipelines.EntityParameters(EntityRenderPipelineVariant.TRANSLUCENT_CULL, null));
  }

  /**
   * Gets the pipeline used for fluids. The fog fix and text shader config options no longer select a shader, as the
   * vanilla entity pipeline already renders fog correctly.
   */
  public static RenderPipeline getConfiguredFluidShader() {
    return getFluidShader();
  }
}
