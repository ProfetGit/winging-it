package traben.entity_model_features;

import traben.entity_model_features.models.parts.EMFModelPartRoot;

/** Compile-only stand-in for the bit of Entity Model Features' public animation API that the mod uses (signatures from EMF 3.3.11). */
public interface EMFAnimationApi {
    static boolean registerAnimationHook(EMFAnimationHook hook) throws Exception {
        throw new UnsupportedOperationException();
    }

    abstract class EMFAnimationHook {
        public void onAnimationEnd(AnimationContext context, boolean wasCancelledByHook) {
        }

        public record AnimationContext(Object activeState, EMFModelPartRoot animatingModelRoot, Throwable error, Object[] partsRequestedToPauseThisAnimation,
            Object animationHandler) {
        }
    }
}
