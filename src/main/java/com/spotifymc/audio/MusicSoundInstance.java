package com.spotifymc.audio;

import java.util.concurrent.CompletableFuture;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

/**
 * A non-positional sound in the Jukebox/Note Blocks category whose audio comes from a
 * {@link MusicStream} rather than a file. ("spotifymc:stream" in sounds.json is marked
 * "stream": true, which makes Minecraft ask us for the stream.)
 */
final class MusicSoundInstance extends AbstractSoundInstance {
    static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("spotifymc", "stream");

    private final MusicStream stream;

    MusicSoundInstance(MusicStream stream) {
        super(ID, SoundSource.RECORDS, SoundInstance.createUnseededRandom());
        this.stream = stream;
        this.relative = true; // follows the listener: same volume everywhere
        this.attenuation = SoundInstance.Attenuation.NONE;
        this.x = this.y = this.z = 0;
    }

    @Override
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
        return CompletableFuture.completedFuture(stream);
    }
}
