package me.totalfreedom.sundries.cmd;

import java.util.List;
import java.util.Optional;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.WritableBookContent;
import io.papermc.paper.datacomponent.item.WrittenBookContent;
import io.papermc.paper.text.Filtered;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.totalfreedommod.cmd.MessageUtils;

@Command(name = "book", description = "Unlock a signed book for editing, lock it again, or change its title or author.", usage = "/book [title <title> | author <author>]")
@Permission(permission = "tfm.player.book", source = SourceType.ONLY_IN_GAME)
public class Command_book extends ItemTextCommand
{
    // Minecraft's own limits. Paper throws an exception for a longer title or page
    private static final int MAX_TITLE_LENGTH = 32;
    private static final int MAX_PAGE_LENGTH = 1024;

    // Titles, authors, and unsigned pages are plain strings, so they can only be formatted with § codes
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    @Completer(value = "author", position = 0)
    public List<String> completeAuthor(Player sender, String partial)
    {
        return visibleNames(sender, partial);
    }

    @Callback
    public void toggleLock(Player sender)
    {
        final ItemStack held = sender.getInventory().getItemInMainHand();

        switch (held.getType())
        {
            case WRITTEN_BOOK -> unlock(sender, held);
            case WRITABLE_BOOK -> lock(sender, held);
            default -> msg(sender, "<red>You must be holding a signed book or a book and quill.");
        }
    }

    @Callback
    @Subcommand("title")
    public void title(Player sender, @Greedy String title)
    {
        final String formatted = toLegacy(title);
        final Optional<WrittenBookContent> book = signedBook(sender, formatted);

        if (book.isEmpty())
            return;

        if (setSignedBook(sender, formatted, book.get().author(), book.get()))
            success(sender, "<success>Title of the book set to <highlight><title></highlight>.",
                    Placeholder.component("title", LEGACY.deserialize(formatted)));
    }

    @Callback
    @Subcommand("author")
    @Permission(permission = "tfm.admin.book.author", source = SourceType.ONLY_IN_GAME)
    public void author(Player sender, @Greedy String author)
    {
        final String formatted = toLegacy(author);
        final Optional<WrittenBookContent> book = signedBook(sender, formatted);

        if (book.isEmpty())
            return;

        if (setSignedBook(sender, book.get().title().raw(), formatted, book.get()))
            success(sender, "<success>Author of the book set to <highlight><author></highlight>.",
                    Placeholder.component("author", LEGACY.deserialize(formatted)));
    }

    /**
     * Turns the signed book into a book and quill. Pages keep their colors, but lose any links.
     */
    private void unlock(Player sender, ItemStack held)
    {
        final List<String> pages = pagesOf(held).stream()
                                                .map(LEGACY::serialize)
                                                .toList();

        if (pages.stream().anyMatch(page -> page.length() > MAX_PAGE_LENGTH))
        {
            msg(sender, "<red>That book has a page that's too long to edit.");
            return;
        }

        final ItemStack unlocked = held.withType(Material.WRITABLE_BOOK);

        unlocked.resetData(DataComponentTypes.WRITTEN_BOOK_CONTENT);
        unlocked.setData(DataComponentTypes.WRITABLE_BOOK_CONTENT, WritableBookContent.writeableBookContent().addPages(pages));

        if (replaceHeldItem(sender, unlocked))
            success(sender, "<success>You may now edit the contents of this book.");
    }

    /**
     * Turns the book and quill into a signed book by {@code sender}, without a title.
     */
    private void lock(Player sender, ItemStack held)
    {
        final List<Component> pages = Optional.ofNullable(held.getData(DataComponentTypes.WRITABLE_BOOK_CONTENT))
                                              .map(WritableBookContent::pages)
                                              .orElse(List.of())
                                              .stream()
                                              .map(Filtered::raw)
                                              .<Component>map(LEGACY::deserialize)
                                              .toList();
        final ItemStack locked = held.withType(Material.WRITTEN_BOOK);

        locked.resetData(DataComponentTypes.WRITABLE_BOOK_CONTENT);
        locked.setData(DataComponentTypes.WRITTEN_BOOK_CONTENT,
                WrittenBookContent.writtenBookContent("", sender.getName()).addPages(pages));

        if (replaceHeldItem(sender, locked))
            success(sender, "<success>This book is now locked.");
    }

    /**
     * The signed book {@code sender} is holding, if {@code text} fits as its title or author.
     * Otherwise empty, and {@code sender} has been told why.
     */
    private Optional<WrittenBookContent> signedBook(Player sender, String text)
    {
        if (text.length() > MAX_TITLE_LENGTH)
        {
            msg(sender, "<red>That can't be longer than <max> characters, and each color code counts as two.",
                    Placeholder.unparsed("max", String.valueOf(MAX_TITLE_LENGTH)));
            return Optional.empty();
        }

        final Optional<WrittenBookContent> book = Optional.ofNullable(
                sender.getInventory().getItemInMainHand().getData(DataComponentTypes.WRITTEN_BOOK_CONTENT));

        if (book.isEmpty())
            msg(sender, "<red>You must be holding a signed book.");

        return book;
    }

    private boolean setSignedBook(Player sender, String title, String author, WrittenBookContent old)
    {
        return changeHeldItem(sender, item -> item.setData(DataComponentTypes.WRITTEN_BOOK_CONTENT,
                WrittenBookContent.writtenBookContent(title, author)
                                  .generation(old.generation())
                                  .resolved(old.resolved())
                                  .addPages(pagesOf(item))));
    }

    private static List<Component> pagesOf(ItemStack signedBook)
    {
        return Optional.ofNullable(signedBook.getData(DataComponentTypes.WRITTEN_BOOK_CONTENT))
                       .map(WrittenBookContent::pages)
                       .orElse(List.of())
                       .stream()
                       .map(Filtered::raw)
                       .toList();
    }

    private static String toLegacy(String text)
    {
        return LEGACY.serialize(MessageUtils.formatChat(text, true, true));
    }
}
