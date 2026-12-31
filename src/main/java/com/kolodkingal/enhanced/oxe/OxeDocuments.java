package com.kolodkingal.enhanced.oxe;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

import java.util.ArrayList;
import java.util.List;

/**
 * The files of Project Sentry (3.45) that lie open all over O.X.E.'s laboratory: written books whose names and pages are
 * translated ({@code book.enhanced.oxe.<n>.title}, {@code .1}, {@code .2}...).
 */
public final class OxeDocuments {
    /** How many pages each file has. */
    static final int[] PAGES = {2, 2, 2, 2, 2, 2, 2, 2, 2, 2};
    public static final int COUNT = PAGES.length;

    /** File number {@code n} (it goes round). */
    public static ItemStack file(int n) {
        int id = Math.floorMod(n, COUNT);
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int page = 1; page <= PAGES[id]; page++) {
            pages.add(Filterable.passThrough(Component.translatable("book.enhanced.oxe." + id + "." + page)));
        }
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                Filterable.passThrough("O.X.E. file " + (id + 1)), "O.X.E. Group", 0, pages, true));
        book.set(DataComponents.CUSTOM_NAME, Component.translatable("book.enhanced.oxe." + id + ".title"));
        return book;
    }

    private OxeDocuments() {
    }
}
