package io.github.mrsamafu.dxball.core;

import java.io.IOException;

/** The player's DX-Ball copy is missing a file, or a file cannot be read. */
public class DataException extends IOException {
    public final String file;

    public DataException(String file, String message) {
        super(file + ": " + message);
        this.file = file;
    }
}
