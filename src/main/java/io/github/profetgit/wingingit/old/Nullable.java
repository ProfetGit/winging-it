package io.github.profetgit.wingingit.old;

import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/** The game before 1.21.11 doesn't ship jspecify. */
@Target(ElementType.TYPE_USE)
public @interface Nullable {}
