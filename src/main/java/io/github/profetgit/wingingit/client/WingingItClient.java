package io.github.profetgit.wingingit.client;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Client entry. */
public final class WingingItClient implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Winging It");

    @Override
    public void onInitializeClient() {
        LOG.info("Winging It client loaded");
    }
}
