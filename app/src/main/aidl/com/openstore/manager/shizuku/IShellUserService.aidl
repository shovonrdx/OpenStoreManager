package com.openstore.manager.shizuku;

import android.os.ParcelFileDescriptor;

/**
 * Privileged Shizuku UserService AIDL contract running at UID 2000 (ADB shell) or UID 0.
 * All commands MUST be strictly parameterized argv arrays — never raw shell strings.
 */
interface IShellUserService {
    void destroy() = 16777114; // Shizuku UserService destroy transaction code

    /**
     * Executes a parameterized command argv via ProcessBuilder (no sh -c interpolation).
     * Returns a 3-element array: [exitCodeString, stdout, stderr].
     */
    String[] exec(in String[] argv, long timeoutMs) = 1;

    /**
     * Executes a parameterized command argv with stdin streamed from inputFd (used for pm install -S).
     * Returns a 3-element array: [exitCodeString, stdout, stderr].
     */
    String[] execWithInput(in String[] argv, in ParcelFileDescriptor inputFd, long timeoutMs) = 2;

    int getUid() = 3;
}
