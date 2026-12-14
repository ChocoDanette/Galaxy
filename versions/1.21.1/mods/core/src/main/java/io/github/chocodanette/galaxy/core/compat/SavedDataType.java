package io.github.chocodanette.galaxy.core.compat;

import java.util.function.Supplier;

import com.mojang.serialization.Codec;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

/**
 * Minecraft 1.21.1 stand-in for 26.x's SavedDataType: saved data described by an id and a
 * codec. 1.21.1 saves data through SavedData.save, so classes using this override save with
 * {@link #save}.
 */
public final class SavedDataType<T extends SavedData> {
    private final String fileName;
    private final Codec<T> codec;
    private final SavedData.Factory<T> factory;

    public SavedDataType(ResourceLocation id, Supplier<T> constructor, Codec<T> codec) {
        this.fileName = id.getNamespace() + "_" + id.getPath().replace('/', '_');
        this.codec = codec;
        this.factory = new SavedData.Factory<>(constructor, (tag, registries) -> load(tag, registries, constructor), null);
    }

    public T get(DimensionDataStorage storage) {
        return storage.computeIfAbsent(factory, fileName);
    }

    public CompoundTag save(T data, CompoundTag tag, HolderLookup.Provider registries) {
        codec.encodeStart(RegistryOps.create(NbtOps.INSTANCE, registries), data)
                .resultOrPartial(error -> org.slf4j.LoggerFactory.getLogger(SavedDataType.class)
                        .error("Could not save {}: {}", fileName, error))
                .ifPresent(encoded -> tag.put("data", encoded));
        return tag;
    }

    private T load(CompoundTag tag, HolderLookup.Provider registries, Supplier<T> constructor) {
        Tag data = tag.get("data");
        if (data == null) {
            return constructor.get();
        }
        return codec.parse(RegistryOps.create(NbtOps.INSTANCE, registries), data)
                .resultOrPartial(error -> org.slf4j.LoggerFactory.getLogger(SavedDataType.class)
                        .error("Could not load {}: {}", fileName, error))
                .orElseGet(constructor);
    }
}
