package pl.tetramus.bettergraphics.client;

import net.minecraft.client.renderer.CloudRenderer;

/** What the cloud renderers of different layers need from each other. */
public interface CloudLayer {
    /** Makes this an additional layer that shows the given cloud map. */
    void bettergraphics$follow(CloudRenderer.TextureData map);

    /** Vertical distance from the camera. */
    double bettergraphics$distance();

    static CloudLayer of(CloudRenderer renderer) { return (CloudLayer) renderer; }
}
