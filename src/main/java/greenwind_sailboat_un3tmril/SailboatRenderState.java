package greenwind_sailboat_un3tmril;

import net.minecraft.client.renderer.entity.state.BoatRenderState;

public final class SailboatRenderState extends BoatRenderState {
    public float steer;
    public float speed;
    public float surge;
    /** -1 to 1: how hard the wind pushes toward the boat's right side. */
    public float windSide;
}
