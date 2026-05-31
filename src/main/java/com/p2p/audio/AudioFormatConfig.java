package com.p2p.audio;

import javax.sound.sampled.AudioFormat;

public class AudioFormatConfig {
    public static final float SAMPLE_RATE = 44100;
    public static final int SAMPLE_SIZE_IN_BITS = 16;
    public static final int CHANNELS = 1;
    public static final boolean SIGNED = true;
    public static final boolean BIG_ENDIAN = false;

    public static final int BUFFER_SIZE = 4096;

    public static AudioFormat getAudioFormat() {
        return new AudioFormat(
                SAMPLE_RATE,
                SAMPLE_SIZE_IN_BITS,
                CHANNELS,
                SIGNED,
                BIG_ENDIAN
        );
    }

    public static int getFrameSize() {
        return (SAMPLE_SIZE_IN_BITS / 8) * CHANNELS;
    }
}