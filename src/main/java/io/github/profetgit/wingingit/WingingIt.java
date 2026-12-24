package io.github.profetgit.wingingit;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Common entry. */
public final class WingingIt implements ModInitializer {
    public static final String ID = "wingingit";
    public static final Logger LOG = LoggerFactory.getLogger("Winging It");

    @Override
    public void onInitialize() {
        LOG.info("Winging It loaded");
    }
}
