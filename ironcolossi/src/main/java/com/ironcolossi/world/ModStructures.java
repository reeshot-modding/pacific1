package com.ironcolossi.world;

import com.ironcolossi.IronColossi;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModStructures {
    public static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, IronColossi.MODID);
    public static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, IronColossi.MODID);

    public static final RegistryObject<StructureType<HangarStructure>> HANGAR = TYPES.register("hangar", () -> () -> HangarStructure.CODEC);
    public static final RegistryObject<StructurePieceType> HANGAR_PIECE = PIECES.register("hangar_piece",
            () -> (StructurePieceType.ContextlessType) HangarPiece::new);
    public static final RegistryObject<StructureType<CityStructure>> CITY = TYPES.register("city", () -> () -> CityStructure.CODEC);
    public static final RegistryObject<StructurePieceType> CITY_PIECE = PIECES.register("city_piece",
            () -> (StructurePieceType.ContextlessType) CityPiece::new);
}
