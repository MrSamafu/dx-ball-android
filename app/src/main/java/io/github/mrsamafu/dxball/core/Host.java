package io.github.mrsamafu.dxball.core;

/** What the engine asks of the device. */
public interface Host {
    /** Plays a sound of the player's copy, given its lower-case file name. */
    void sound(String name);

    /** Starts a piece of music for the menu or for a board, or stops it. */
    void music(boolean on);

    /** Asks the player's name, to be given back with {@link Game#nameEntered}. */
    void askName();

    /** The table to keep, in the 660-byte layout of score.dat. */
    void saveScores(byte[] table);

    /** Lets the player point to another DX-Ball copy. */
    void chooseFiles();

    void leave();
}
