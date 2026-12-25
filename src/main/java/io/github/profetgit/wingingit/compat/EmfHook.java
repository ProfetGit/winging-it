package io.github.profetgit.wingingit.compat;

import traben.entity_model_features.EMFAnimationApi;
import traben.entity_model_features.models.parts.EMFModelPartRoot;

/** The only class that names Entity Model Features' types (compiled against dev/stubs/emf); loaded only when it is there. */
final class EmfHook extends EMFAnimationApi.EMFAnimationHook {
    static void register() throws Exception {
        EMFAnimationApi.registerAnimationHook(new EmfHook());
    }

    static boolean animates(Object root) {
        return root instanceof EMFModelPartRoot emf && emf.hasAnimation();
    }

    @Override
    public void onAnimationEnd(AnimationContext context, boolean wasCancelledByHook) {
        Emf.finished(context.animatingModelRoot());
    }
}
