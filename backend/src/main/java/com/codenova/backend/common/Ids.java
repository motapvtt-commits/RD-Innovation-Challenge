package com.codenova.backend.common;

import java.security.SecureRandom;
import java.util.HexFormat;

/** Readable ids: a prefix plus 10 random hex characters, e.g. {@code doc_7f3a9c21d0}. */
public final class Ids {

    private static final SecureRandom RANDOM = new SecureRandom();

    private Ids() {
    }

    public static String newId(String prefix) {
        byte[] bytes = new byte[5];
        RANDOM.nextBytes(bytes);
        return prefix + "_" + HexFormat.of().formatHex(bytes);
    }
}
