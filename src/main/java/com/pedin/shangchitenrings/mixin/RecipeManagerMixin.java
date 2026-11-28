package com.pedin.shangchitenrings.mixin;

import com.pedin.shangchitenrings.ShangChiTenRingsMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(RecipeManager.class)
public abstract class RecipeManagerMixin {
    @Shadow
    private RecipeMap recipes;

    @Inject(
            method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/crafting/RecipeHolder;)Ljava/util/Optional;",
            at = @At("HEAD"),
            cancellable = true
    )
    private <I extends RecipeInput, T extends Recipe<I>> void onGetRecipeForWithCache(
            RecipeType<T> recipeType,
            I input,
            Level level,
            RecipeHolder<T> lastRecipe,
            CallbackInfoReturnable<Optional<RecipeHolder<T>>> cir
    ) {
        tryOverrideNineNetherite(recipeType, input, cir);
    }

    @Inject(
            method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;",
            at = @At("HEAD"),
            cancellable = true
    )
    private <I extends RecipeInput, T extends Recipe<I>> void onGetRecipeForDirect(
            RecipeType<T> recipeType,
            I input,
            Level level,
            CallbackInfoReturnable<Optional<RecipeHolder<T>>> cir
    ) {
        tryOverrideNineNetherite(recipeType, input, cir);
    }

    @Unique
    @SuppressWarnings("unchecked")
    private <I extends RecipeInput, T extends Recipe<I>> void tryOverrideNineNetherite(
            RecipeType<T> recipeType,
            I input,
            CallbackInfoReturnable<Optional<RecipeHolder<T>>> cir
    ) {
        if (recipeType != RecipeType.CRAFTING || !(input instanceof CraftingInput ci)) {
            return;
        }
        if (ci.width() != 3 || ci.height() != 3 || ci.ingredientCount() != 9) {
            return;
        }
        for (int i = 0; i < 9; i++) {
            if (!ci.getItem(i).is(Items.NETHERITE_INGOT)) {
                return;
            }
        }
        ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, ShangChiTenRingsMod.id("ten_rings_right"));
        RecipeHolder<?> holder = this.recipes.byKey(key);
        if (holder != null) {
            cir.setReturnValue(Optional.of((RecipeHolder<T>) holder));
        }
    }
}
